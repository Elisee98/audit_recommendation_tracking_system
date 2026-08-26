# Credential Rotation Runbook

This runbook is for an authorized operator performing a planned, manual rotation. It does not rotate credentials and must not contain real credential values.

## Scope and approvals

1. Obtain approval for the maintenance window and identify the credential owner.
2. Record the affected environment, applications, integrations, and rollback owner.
3. Confirm that a tested backup of the current environment configuration exists in the approved secret store.
4. Never commit credentials to Git, deployment packages, logs, tickets, or screenshots.

## JWT signing secret

Rotating the JWT signing secret invalidates all active access tokens. Schedule the change when forced reauthentication is acceptable.

1. Generate a cryptographically random secret using the organization-approved secret manager or password generator.
2. Store the new value in the approved secret store with a new version; keep the previous version available only for rollback during the maintenance window.
3. Update the backend runtime secret through the deployment environment's protected configuration mechanism.
4. Restart the backend manually using the normal testing-server procedure.
5. Verify that anonymous protected requests return `401`, a fresh login succeeds, owner notification requests succeed, and cross-user notification requests return `403`.
6. Confirm that tokens issued before the rotation are rejected.
7. After the agreed observation period, retire the previous secret version according to the organization's retention policy.

Rollback: restore the previous secret version, restart the backend, and repeat the authentication checks. Rolling back makes previously issued tokens valid again until they expire.

## Database credentials

A database credential change requires separate approval because it changes authentication between the backend and PostgreSQL.

1. Back up the current protected runtime configuration.
2. Create or rotate the database credential using PostgreSQL administration controls without changing schema or data.
3. Update the corresponding value in the approved secret store and backend runtime configuration.
4. Restart the backend manually and verify startup, Flyway validation, health checks, and representative read/write operations.
5. Revoke the previous credential only after the new credential is verified.

Rollback: restore the previous database credential and runtime configuration, restart the backend, and verify connectivity. If the previous database credential was already revoked, an authorized database administrator must re-enable or reset it.

## SMTP and external-service credentials

1. Create a replacement credential at the provider without revoking the current one.
2. Store and configure the replacement through the approved secret-management process.
3. Restart the affected process manually and perform a non-sensitive delivery or connectivity test.
4. Revoke the previous credential only after successful verification.

Rollback: restore the previous credential while it remains active, restart the affected process, and repeat the connectivity test.

## Completion record

Record only metadata: credential type, environment, secret-store version identifier, operator, approver, change time, validation results, rollback outcome if used, and old-version retirement time. Do not record secret values.
