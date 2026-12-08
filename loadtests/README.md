# Load tests (Phase 8)

Measures the cost of the Zero Trust controls by sending the same authenticated request, `GET /records` as alice, to the baseline and to the Zero Trust deployment.

| Target | Path |
|---|---|
| baseline | http://localhost:8090/api/records |
| zerotrust | http://localhost:8080/service-1/api/records (Gateway, Policy Service, Service-1) |

## Tests

| Test | Load | Purpose |
|---|---|---|
| latency | 1 virtual user, 500 sequential requests | Per-request latency without concurrency |
| load | 20 virtual users, 60 seconds, closed loop | Throughput and latency under concurrency |

Each run executes both tests against both targets. Runs alternate which target goes first. The default is 5 runs.

## Prerequisites

Install k6 (once):

```powershell
winget install k6 --source winget
```

Open a new terminal afterwards and check `k6 version`.

## Prepare the stack

The load test raises the Gateway rate limit so the limiter does not dominate the measurement, and runs the baseline in a container with the same 256 MB heap as the other services.

```powershell
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml up -d --build
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml restart service-1 baseline
docker compose ps
```

Restarting Service-1 and the baseline clears their in-memory records so both targets return the same 10 records. Wait until `docker compose logs --tail 3 gateway baseline` shows both applications started.

Stop other heavy programs and keep the laptop plugged in. Do not run the attack script during the load test.

## Run

From the project root:

```powershell
powershell -ExecutionPolicy Bypass -File loadtests\run-loadtests.ps1
```

Five runs take roughly 20 minutes. The script writes `runs-<time>.csv` (every run) and `summary-<time>.csv` (mean and standard deviation per target and test) to `loadtests/results/`. Raw per-run JSON files are not committed.

## Restore the normal stack

```powershell
docker compose up -d --remove-orphans
```

This restores the default Gateway rate limit and removes the baseline container.

## Interpreting the results

- The Zero Trust path has two network hops (Gateway, then Service-1) and one Policy Service call that also writes an audit row to PostgreSQL. The baseline has a single hop. The measured difference is the cost of that whole design, not of one component.
- k6, Keycloak, PostgreSQL and all services share one machine, so absolute numbers are specific to this machine. Use the comparison between targets and report the spread across runs.
- The rate limiter is still active in the Zero Trust path but its limit is raised, so these figures do not show how the default limit behaves.
- Before measuring, the script waits until the target returns `200`, then runs a 30 second warm-up with 20 parallel requests so the JVMs reach a steady state (set `WARMUP_SECONDS` to change it). If the first requests after a start are denied, each attempt is printed. In one observed case the first Zero Trust request returned `403` because the Gateway's call to the Policy Service exceeded its 2 second timeout (fail-closed); steady-state requests then succeeded. Results measure steady state, not the first request after a start.
- `FailedPct` should be 0. A non-zero value means denials, rate limiting or timeouts occurred and the run needs investigation before its numbers are used.

## Resuming an interrupted campaign

`-Runs` is the last run number and `-StartRun` is the first run to execute. The script deletes earlier per-run JSON files only when `-StartRun` is 1. To continue after run 2 finished:

```powershell
powershell -ExecutionPolicy Bypass -File loadtests\run-loadtests.ps1 -StartRun 3 -Runs 5
```

Check `loadtests\results\` first: a finished run leaves four files (`baseline` and `zerotrust`, `latency` and `load`). Delete the files of any run that did not finish all four before resuming. If a campaign is resumed after a restart, state that it was run in more than one session when reporting results.
