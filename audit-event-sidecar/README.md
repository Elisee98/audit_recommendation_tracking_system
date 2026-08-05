# Audit Event Sidecar

Standalone, non-intrusive event logging service for the audit tracking system.

It does not import, edit, or run inside the Spring Boot or React application. Delete this folder to remove it.

## What It Captures

- `page.view` when the React route changes.
- `ui.click` for buttons, links, submit inputs, role buttons, and elements with `data-audit-action`.
- `api.request` for non-GET `fetch` calls, including creates, updates, submits, uploads, and deletes.
- `api.request_failed` for failed non-GET `fetch` calls.
- Optional custom events from your app or browser console using `window.auditTrack(action, metadata)`.

## Data Path

1. Browser sends event to `POST http://localhost:8090/events`.
2. Sidecar accepts immediately with HTTP `202`.
3. Event enters an in-memory queue.
4. Background flusher writes batches to PostgreSQL table `audit_event_logs`.
5. Dashboard reads from the sidecar API at `/api/events`.

## Install

```powershell
cd C:\Users\hak2507001705\audit_tracking_system\audit-event-sidecar
copy .env.example .env
npm install
npm start
```

Dashboard:

```text
http://localhost:8090/dashboard
```

Health check:

```text
http://localhost:8090/health
```

## Plug Into Frontend

Add only this script tag to `audit-frontend/public/index.html`, just before `</body>`:

```html
<script>
  window.auditTrackerConfig = { endpoint: 'http://localhost:8090/events' };
</script>
<script async src="http://localhost:8090/tracker.js"></script>
```

That is the only frontend hook. Removing those two script tags disables tracking.

## Database

The sidecar creates this table automatically on startup:

```sql
audit_event_logs
```

The schema is in `schema.sql`.

## Remove

1. Stop the sidecar process.
2. Remove the two script tags from `audit-frontend/public/index.html`.
3. Delete this folder:

```text
C:\Users\hak2507001705\audit_tracking_system\audit-event-sidecar
```

Optional database cleanup:

```sql
DROP TABLE IF EXISTS audit_event_logs;
```
