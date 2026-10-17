# Security Policy — ARTS

This document records the security controls for secret handling and the
mandatory remediation steps for the credential exposure found during the
architecture review. It contains no real secret values.

## Reporting a vulnerability

Report suspected vulnerabilities privately to the platform security owner.
Do not open public issues, and never paste credentials, tokens, or customer data
into tickets, chat, or screenshots.

## Secret handling policy

1. **No secret ever lives in Git.** Real values belong only in the deployment
   environment's approved secret store (or a gitignored `.env` for local dev).
2. **Only `*.example` files are committed**, and they must contain obvious
   placeholders (`changeme`, `replace-with-...`) — never a real value.
3. **CI is a hard gate.** `gitleaks` runs on every pipeline (`.gitlab-ci.yml`
   `security:gitleaks`) and fails the build when a secret is detected.
4. **Gitignored surfaces** (enforced in `.gitignore`): `.env`, `.env.*`,
   `application-local.properties`, `*.pem`, `*.key`, `*.p12`, `*.jks`,
   `*.keystore`, `secrets/`, `uploads/`, `backups/`.
5. **Rotate on suspicion.** Any secret that has ever been committed or shared is
   considered compromised and must be rotated.

## Mandatory remediation (Phase 0 emergency actions)

The following values were found committed in the working tree. They are treated
as compromised and **must be rotated and purged**:

| Finding | Where | Action |
|---|---|---|
| Database password (`admin12345!`) | `microservices/auth-service/.env`, `application-local.properties` | Rotate the DB credential (see `deployment/CREDENTIAL_ROTATION_RUNBOOK.md`), purge from history |
| Shared JWT signing secret | `microservices/auth-service/.env`, `application-local.properties` | Rotate the signing key; all sessions are invalidated on rotation |

Because every service validates JWTs with the same symmetric secret, the JWT
secret must be rotated first. Recommended target state is asymmetric signing
(RS256): auth-service signs with a private key, other services verify with the
public key, so a verifier leak can no longer mint tokens.

### Steps

1. Generate new secrets with the approved secret manager; store them versioned.
2. Update the deployment runtime configuration (never commit).
3. Restart services and verify: anonymous protected calls return `401`, a fresh
   login succeeds, and previously issued tokens are rejected.
4. Purge the exposed values from Git history (`git filter-repo`) and force-push
   during the agreed maintenance window.
5. Revoke the old DB credential once the new one is verified.

## Build-time hardening already in place

- Outbound HTTP clients use explicit connect/read timeouts and Resilience4j
  circuit breakers so a slow peer cannot exhaust request threads.
  Every service declares `http.client.connect-timeout-ms` /
  `http.client.read-timeout-ms` (see `application.properties`); ops-service
  and notification-service declare them as reserved keys — neither service
  makes outbound REST calls today, so the keys are unused until a future
  outbound client needs them.
- `application-local.properties` is filtered out of the build output (see each
  service's `pom.xml` `<resources>` block), so local secrets never enter the jar.
- `deployment/backend-test-server.env` is gitignored (see `.gitignore:58`);
  it is a local-only deploy file and is never committed.

## Shared module (Phase 1)

- `microservices/rra-common` is the single definition of the duplicated
  security/common code: `JwtUtil` (verify-only), `JwtAuthFilter`
  (email+department+role header injection, upper-cased roles),
  `CurrentUser` + `CurrentUserArgumentResolver` (+ MVC registration),
  `CorrelationIdFilter`, `CorrelationIdRequestInterceptor`, `ApiErrorResponse`
  and the abstract `BaseGlobalExceptionHandler`. It auto-registers via
  `CommonAutoConfiguration`.
- Consumers: audit-service, evidence-service, report-service,
  notification-service, ops-service (each declares `com.rra:rra-common` and
  imports `com.rra.common.*`; per-service `GlobalExceptionHandler`s keep only
  their service-specific exceptions, e.g. `ResourceNotFoundException`,
  `BusinessRuleException`, `AuditServiceUnavailableException`).
- Deliberately NOT migrated: auth-service keeps its own minting `JwtUtil`,
  DB-backed `JwtAuthFilter` (loads `User` + `ROLE_<db-role>`), and
  `User`-resolving `CurrentUser` stack — sharing it would couple the token
  issuer to its verifiers. api-gateway (reactive) and eureka-server (registry)
  have no JWT/security duplication to share.
- Build order: `mvn -f microservices/rra-common/pom.xml install` first
  (CI `microservices:test` does this), then per-service builds.