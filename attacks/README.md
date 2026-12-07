# Attack simulations (Phase 7)

Run from the project root with Keycloak, the target services and (for Zero Trust) the gateway, policy service and service-1 running.

```powershell
powershell -ExecutionPolicy Bypass -File attacks\run-attacks.ps1 -Target Baseline
powershell -ExecutionPolicy Bypass -File attacks\run-attacks.ps1 -Target ZeroTrust
powershell -ExecutionPolicy Bypass -File attacks\run-attacks.ps1
```

Targets:

| Target | Entry point | Security |
|---|---|---|
| Baseline | http://localhost:8090 | Valid login token only |
| ZeroTrust | http://localhost:8080 | Gateway, policy service, rate limiting, audit log |

Verdicts: ALLOWED (2xx), BLOCKED (400, 401, 403, 429), OTHER (any other code), N/A (control does not exist in that target).

Results are written to `attacks/results/` as CSV.

Brute-force login is not scripted because it would lock the test accounts. Keycloak brute-force protection is shared by both targets.
