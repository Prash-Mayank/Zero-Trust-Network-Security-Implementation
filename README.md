# Zero Trust Network Security Implementation (BT0231)

Capstone Project, Galgotias University. Team: Aman Dixit, Mayank Prashar. Guide: Mr. Manish Pandey.

Status: Phase 0 and Phase 1 done. Phase 2 (service-1) done. Phase 3 (gateway) done. Phase 4 (policy service and audit log) added. Network isolation, baseline, attacks and load tests come next.

## Folder layout

```
docker-compose.yml   Keycloak + PostgreSQL
keycloak/            realm import (roles, users, client)
scripts/             helper scripts (get-token.sh)
gateway/             Phase 3
policy-service/      Phase 4
service-1..3/        Phase 2 onward
baseline/            Phase 6 (login-only version)
attacks/             Phase 7
loadtests/           Phase 8
docs/                diagrams, logs, screenshots
```

## Prerequisites

Docker Desktop, JDK 17+, Maven, Git, curl, python3.

## Start the identity provider

```
cp .env.example .env
docker compose up -d
docker compose logs -f keycloak
```

Keycloak: http://localhost:8081 (admin console login = KC_ADMIN_USERNAME / KC_ADMIN_PASSWORD from .env).
The realm `zerotrust` is imported automatically from `keycloak/zerotrust-realm.json`.

## Test accounts (development only)

| User | Password | Role |
|---|---|---|
| alice | Alice@12345 | USER |
| bob | Bob@12345 | ADMIN (must set up TOTP at first browser login) |
| carol | Carol@12345 | AUDITOR |

## Phase 1 checks

1. Get a token for alice:
   `./scripts/get-token.sh alice 'Alice@12345'`
   You should see a long token and the decoded claims (look for `exp`, `iss` and `realm_access.roles`).
2. Wrong password: `./scripts/get-token.sh alice wrong` should print an error.
3. Brute force: five wrong attempts in a row should lock alice for a while (the realm uses brute-force protection).
4. Admin MFA: open http://localhost:8081/realms/zerotrust/account, log in as bob, set up an authenticator app. Until TOTP is set up, bob cannot get a token by script. After setup use `./scripts/get-token.sh bob 'Bob@12345' <6-digit-code>`.

## Stop and reset

```
docker compose down
docker compose down -v
```

## Security notes

- Passwords here are for local development only. Change them before any other use.
- `.env` is ignored by Git. Do not commit it.
- `start-dev` and `sslRequired: none` are for local development, not production.

## Phase 2: service-1

Spring Boot 3.3.5 resource service, Java 17, port 8082 (bound to 127.0.0.1). It validates Keycloak tokens itself and keeps records in memory.

| Method | Path | Who |
|---|---|---|
| GET | /api/health | anyone |
| GET | /api/records | USER (own records), ADMIN and AUDITOR (all) |
| GET | /api/records/{id} | owner, ADMIN, AUDITOR |
| POST | /api/records | USER, ADMIN |
| DELETE | /api/records/{id} | ADMIN |

Everything else is denied by default.

Run the tests, then start it:

```
cd service-1
mvn test
mvn spring-boot:run
```

Try it (Git Bash, Keycloak running):

```
TOKEN=$(./scripts/get-token.sh alice 'Alice@12345' 2>/dev/null)
curl -i http://localhost:8082/api/records
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8082/api/records
curl -i -X POST -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"text":"first note"}' http://localhost:8082/api/records
curl -i -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8082/api/records/1
```

Expected: no token gives 401, alice can read and create, alice deleting gives 403.

## Phase 3: gateway

Spring Cloud Gateway (Spring Boot 3.3.5, Spring Cloud 2023.0.3), port 8080 (bound to 127.0.0.1).

- Validates the Keycloak token on every request (signature, expiry, issuer).
- Only `/service-1/api/**` is allowed, and only for USER, ADMIN or AUDITOR. Everything else is denied.
- `GET /service-1/api/health` is public.
- Rate limit per client IP and per user: 20 requests burst, 10 per second refill (`gateway.rate-limit.*` in application.yml). Over the limit gives 429.
- Forwards the token to service-1, which checks it again.

Run the tests, then start service-1 and the gateway in two terminals:

```
cd gateway
mvn test
mvn spring-boot:run
```

Try it (PowerShell, Keycloak, service-1 and gateway running). The same checks as Phase 2, but through port 8080:

```
$r = Invoke-RestMethod -Method Post -Uri http://localhost:8081/realms/zerotrust/protocol/openid-connect/token -Body @{client_id='zt-client';grant_type='password';username='alice';password='Alice@12345'}
$t = $r.access_token
Set-Content body.json '{"text":"via gateway"}'
curl.exe -i http://localhost:8080/service-1/api/records
curl.exe -i -H "Authorization: Bearer $t" http://localhost:8080/service-1/api/records
curl.exe -i -X POST -H "Authorization: Bearer $t" -H "Content-Type: application/json" -d "@body.json" http://localhost:8080/service-1/api/records
curl.exe -i -H "Authorization: Bearer $t" http://localhost:8080/other
```

Expected: 401, 200, 201, 403.

Rate limit check: run the second command 30 times quickly; some should return 429.

```
1..30 | ForEach-Object { (curl.exe -s -o NUL -w "%{http_code}" -H "Authorization: Bearer $t" http://localhost:8080/service-1/api/records); " " }
```

Note: service-1 on port 8082 is still reachable directly until Phase 5 (network isolation).

From Phase 4 the gateway also asks the policy service before forwarding (see below). Start the policy service before the gateway or every authenticated request is denied (the gateway fails closed).

## Phase 4: policy service and audit log

Spring Boot 3.3.5 + JPA + PostgreSQL, port 8083 (bound to 127.0.0.1).

- `POST /internal/decide` takes subject, roles, method, path and IP, and returns allow or deny with a reason. It needs the header `X-Internal-Key` (same value as `POLICY_INTERNAL_KEY` on the gateway). Only the gateway calls it.
- Rules live in the `policy_rule` table: role, method (or `*`), Ant path pattern, allowed hours (UTC, start inclusive, end exclusive), and an optional IP prefix. Default is deny. Six starter rules are created on first start.
- Every decision, allowed or denied, is written to the `audit_event` table: time, subject, roles, method, path, IP, result and reason. Tokens and passwords are never stored.
- `GET /policy/audit` (through the gateway) shows the latest 100 events. Only AUDITOR and ADMIN may read it. Add `?allowed=false` to see denials only.
- The gateway fails closed: if the policy service is down or slow (2 seconds), the request is denied with 403.

### One-time database setup

The postgres container now publishes port 5432 on 127.0.0.1 and creates a `policy` database on a fresh volume. Your existing volume already exists, so create the database by hand once:

```
docker compose up -d
docker exec zt-postgres psql -U keycloak -d keycloak -c "CREATE DATABASE policy;"
```

Use your KC_DB_USERNAME from `.env` instead of `keycloak` if you changed it.

### Run

```
cd policy-service
mvn test
```

Set the database password (the KC_DB_PASSWORD from `.env`) and an internal key, then start it in PowerShell:

```
$env:POLICY_DB_PASSWORD="your-db-password"
$env:POLICY_INTERNAL_KEY="choose-a-long-random-value"
mvn spring-boot:run
```

Start the gateway in a new terminal with the same key:

```
$env:POLICY_INTERNAL_KEY="choose-a-long-random-value"
mvn spring-boot:run
```

### Check (PowerShell, everything running)

```
$r = Invoke-RestMethod -Method Post -Uri http://localhost:8081/realms/zerotrust/protocol/openid-connect/token -Body @{client_id='zt-client';grant_type='password';username='alice';password='Alice@12345'}
$t = $r.access_token
curl.exe -i -H "Authorization: Bearer $t" http://localhost:8080/service-1/api/records
curl.exe -i -X DELETE -H "Authorization: Bearer $t" http://localhost:8080/service-1/api/records/1
curl.exe -i -H "Authorization: Bearer $t" http://localhost:8080/policy/audit
```

Expected: 200, 403 (the policy service denies USER delete), 403 (USER cannot read the audit log).

Then read the audit log as carol (AUDITOR):

```
$c = (Invoke-RestMethod -Method Post -Uri http://localhost:8081/realms/zerotrust/protocol/openid-connect/token -Body @{client_id='zt-client';grant_type='password';username='carol';password='Carol@12345'}).access_token
curl.exe -s -H "Authorization: Bearer $c" http://localhost:8080/policy/audit
curl.exe -s -H "Authorization: Bearer $c" "http://localhost:8080/policy/audit?allowed=false"
```

You should see alice's allowed GET and denied DELETE, and carol's own audit read.

Stop the policy service and repeat the first alice call: it must return 403.
