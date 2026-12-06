# Phase 5 - Network isolation

All Java services run as containers. Only two ports are published to the host.

| Container | Networks | Published port |
|---|---|---|
| zt-gateway | edge-net, app-net | 8080 |
| zt-keycloak | edge-net, app-net, db-net | 8081 |
| zt-service-1 | app-net | none |
| zt-policy | app-net, db-net | none |
| zt-postgres | db-net | none |

app-net and db-net are internal Docker networks with no route to the host.

## Start

Add `POLICY_INTERNAL_KEY` to `.env` (a new random value, never committed), stop any Maven-run services, then:

```powershell
docker compose up -d --build
docker compose ps
```

## Checks

Direct access must fail (connection refused):

```powershell
curl.exe -i http://localhost:8082/api/health
curl.exe -i http://localhost:8083/internal/decide
```

Access through the gateway must still work (alice token, expected 200):

```powershell
curl.exe -i -H "Authorization: Bearer $t" http://localhost:8080/service-1/api/records
```

Record the observed results here only after running them.
## Observed results
Docker deployment verification:
| Check | Observed result |
|---|---|
| Docker Compose containers | All five containers running |
| PostgreSQL health | Healthy |
| Published host ports | Gateway 8080, Keycloak 8081 only |
| Direct Service-1 access (8082) | Connection refused |
| Direct Policy Service access (8083) | Connection refused |
| Alice GET through Gateway | HTTP 200 OK |
| Alice DELETE through Gateway | HTTP 403 Forbidden |
Gateway GET response body: `[]`.
These results confirm host-port isolation and the tested role-based access restrictions.
