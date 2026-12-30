# Event Sidecar Deployment Status

The event sidecar is optional and is disabled for all ARTS deployments until its authentication, event-data authorization, and database migration design receive separate approval.

Deployment requirements:

- Do not add the sidecar tracker scripts to the frontend.
- Do not start the sidecar process; it is not part of the local ARTS startup.
- Do not activate the Compose profile named event-sidecar-disabled.
- Do not publish or permit inbound access to the event sidecar on host port `8090`.
- Do not configure a reverse proxy route to the sidecar.
- Do not share the ARTS JWT signing secret with the sidecar.
- Do not run the sidecar startup process, because it currently attempts to create its own database objects.

The normal backend, frontend, PostgreSQL, Prometheus, and Grafana services do not require the event sidecar. Disabling it does not change ARTS workflows, roles, permissions, statuses, API contracts, or token contracts.

Verification before packaging the frontend:

```powershell
npm.cmd run build
rg -F "localhost:8090" build
```

The `rg` command must return no matches. Also verify that the deployment firewall does not publish port `8090`.


