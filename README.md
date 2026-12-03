# Zero Trust Network Security Implementation (BT0231)

Capstone Project, Galgotias University. Team: Aman Dixit, Mayank Prashar. Guide: Mr. Manish Pandey.

Status: Phase 0 and Phase 1 done. Phase 2 (service-1) added. Gateway, policy service and the other services come next.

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
