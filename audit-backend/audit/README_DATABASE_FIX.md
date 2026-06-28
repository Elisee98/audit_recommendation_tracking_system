# Database Schema Fix for Role Column

## Problem
The `role` column addition failed because:
1. Hibernate tried to add a NOT NULL column to an existing table with data
2. Existing users have NULL values, causing the constraint to fail
3. The column state is now inconsistent

## Solution

Run the SQL script `fix_role_column.sql` in your PostgreSQL database:

```bash
psql -U postgres -d auditdb -f fix_role_column.sql
```

Or manually execute the SQL commands in your PostgreSQL client.

## Alternative: Drop and Recreate (Development Only)

If you don't have important data, you can drop and recreate the database:

```sql
DROP DATABASE auditdb;
CREATE DATABASE auditdb;
```

Then restart the Spring Boot application and it will recreate all tables with the correct schema.

## After Fixing

1. Restart the Spring Boot application
2. Verify users can login successfully
3. New users will automatically get the default role (DEPARTMENTAL_STAFF) if not specified
4. Existing users will have DEPARTMENTAL_STAFF as their role - you can update them via the User Management page (if you're an admin)

