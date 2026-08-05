# Performance Benchmarking

Decoupled benchmarking layer for the Audit Tracking System. No application code is touched —
this directory and the CI stage are entirely separate infrastructure.

## Tooling: k6

Scripts run against a deployed environment and report throughput, latency percentiles, and
error rates. k6 runs as a single binary or the `grafana/k6` Docker image.

## Profiles

| Profile | Scenario                 | Purpose                                  |
| ------- | ------------------------ | ---------------------------------------- |
| smoke   | 1 VU, 30s                | CI sanity gate after deploy              |
| load    | ramp 0 → 50 VUs, 5m      | realistic day-to-day traffic             |
| stress  | ramp 0 → 300 VUs, 8m     | find the saturation point (scale ceiling)|
| soak    | 25 VUs, 30m              | detect memory leaks / slow degradation   |

## Thresholds (defined in `k6/load-test.js`)

- Error rate `< 1%`
- `p95` latency `< 300 ms`, `p99` `< 800 ms` across endpoints
- Login (`p95` `< 1 s`, `p99` `< 2 s`)

Any threshold breach fails the run (CI job fails) — that is the signal to act.

## Run locally

```bash
k6 run --env PROFILE=load --env BASE_URL=http://localhost:8081/api performance/k6/load-test.js
# or via Docker:
docker run --rm -v "$PWD/performance/k6:/scripts" grafana/k6 run \
  --env PROFILE=stress --env BASE_URL=http://localhost:8081/api /scripts/load-test.js
```

Set `PERF_EMAIL` / `PERF_PASSWORD` to the credentials that exist on the target environment
(the default is the demo auditor account seeded in the `dev` profile).

## Run in CI

The `.gitlab-ci.yml` `performance` stage runs the load profile. Trigger it:

- On a schedule (`$CI_PIPELINE_SOURCE == "schedule"`), or
- Manually via "Run pipeline" with a variable `PERF_RUN=load`, pointing `PERF_BASE_URL`
  at the staging/pre-prod API.

Artifacts (`load-test.json`) are kept for trending.

## Reading results

- `http_reqs` / iteration rate → throughput
- `http_req_duration` percentiles → latency
- `http_req_failed` → error rate
- `iterations` under stress = scale ceiling; the ramp stage where error rate/latency
  degrades is your saturation point. Cross-check with Grafana (JVM heap, Hikari pool,
  Tomcat threads, DB) to identify the bottleneck resource.
