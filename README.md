# Zero Trust Network Security Implementation (BT0231)

**Capstone Project — Galgotias University, Academic Year 2026–2027**

- **Team:** Aman Dixit, Mayank Prashar
- **Project Guide:** Mr. Manish Pandey
- **Project ID:** BT0231

## Project Overview

This project demonstrates Zero Trust Network Security using identity-based authentication, policy-driven authorization, least-privilege access, default-deny security, and audit-oriented access controls.

**Core principle:** Never Trust, Always Verify.

## Project Status

| Phase | Description | Status |
|---|---|---|
| Phase 0 | Project setup and infrastructure preparation | Completed |
| Phase 1 | Identity infrastructure — Keycloak and PostgreSQL | Completed |
| Phase 2 | Service-1 — JWT validation and role-based access control | Completed |
| Phase 3 | API Gateway — JWT security and rate limiting | Completed |
| Phase 4 | Policy Service | Implementation present; execution and testing pending |
| Phase 5 | Additional Zero Trust security enhancements | Planned |
| Phase 6 | Baseline login-only implementation | Planned |
| Phase 7 | Security attack simulations | Planned |
| Phase 8 | Load testing and performance evaluation | Planned |

## Folder Structure

```text
Zero-Trust-Network-Security-Implementation/
│
├── docker-compose.yml
├── .env.example
├── .gitignore
│
├── keycloak/                 # Realm configuration, roles, users and client
├── scripts/                  # Helper scripts (get-token.sh)
│
├── gateway/                  # Phase 3: API Gateway
├── policy-service/           # Phase 4: Policy Service
│
├── service-1/                # Phase 2: Resource service
├── service-2/                # Additional resource service
├── service-3/                # Additional resource service
│
├── baseline/                 # Phase 6: Login-only baseline
├── attacks/                  # Phase 7: Security attack simulations
├── loadtests/                # Phase 8: Load testing
└── docs/                     # Diagrams, logs and screenshots
```

## Prerequisites

Install the following tools:

- Docker Desktop
- JDK 17 or later
- Apache Maven
- Git
- curl
- Python 3

## Identity Infrastructure — Keycloak and PostgreSQL

### 1. Configure environment

Copy the example environment file:

```bash
cp .env.example .env
```

Configure the required environment variables in `.env`.

**Important:** `.env` contains local configuration and credentials. It is ignored by Git and must never be committed.

### 2. Start the infrastructure

From the project root:

```bash
docker compose up -d
```

Check container status:

```bash
docker compose ps
```

View Keycloak logs:

```bash
docker compose logs -f keycloak
```

### 3. Access Keycloak

- **Keycloak Admin Console:** http://localhost:8081
- **Realm:** `zerotrust`
- **Admin credentials:** `KC_ADMIN_USERNAME` and `KC_ADMIN_PASSWORD` from `.env`

The `zerotrust` realm is imported from:

```text
keycloak/zerotrust-realm.json
```

### 4. Development test accounts

| Username | Password | Role |
|---|---|---|
| alice | Alice@12345 | USER |
| bob | Bob@12345 | ADMIN |
| carol | Carol@12345 | AUDITOR |

These accounts are for local development and testing only.

Bob's ADMIN account requires TOTP setup at first browser login.

## Phase 1: Identity Infrastructure

Phase 1 establishes authentication and identity management through Keycloak.

### Features

- Keycloak identity provider
- PostgreSQL database
- `zerotrust` realm
- `zt-client` client
- ADMIN, AUDITOR and USER roles
- Development test users
- JWT access tokens
- Token expiry and issuer claims
- Brute-force protection
- TOTP-based MFA for the administrator account

### Token verification

Get an access token for Alice:

```bash
./scripts/get-token.sh alice 'Alice@12345'
```

Check the decoded token claims:

- `iss` — token issuer
- `exp` — token expiration
- `realm_access.roles` — assigned realm roles

Test an incorrect password:

```bash
./scripts/get-token.sh alice wrong
```

The request should fail.

### Admin MFA

Open:

http://localhost:8081/realms/zerotrust/account

Log in as Bob and configure an authenticator application.

After TOTP setup, obtain a token using:

```bash
./scripts/get-token.sh bob 'Bob@12345' <6-digit-code>
```

## Phase 2: Service-1 — Resource Service

**Technology:** Spring Boot 3.3.5, Java 17

**Port:** 8082

Service-1 is a resource server that independently validates Keycloak JWT tokens and applies role-based access control.

### Access control

| Method | Endpoint | Authorized access |
|---|---|---|
| GET | `/api/health` | Public |
| GET | `/api/records` | USER (own records), ADMIN, AUDITOR |
| GET | `/api/records/{id}` | Owner, ADMIN, AUDITOR |
| POST | `/api/records` | USER, ADMIN |
| DELETE | `/api/records/{id}` | ADMIN |

All other access is denied by default.

Records are stored in memory for this academic prototype.

### Run Service-1

From the project root:

```bash
cd service-1
mvn test
mvn spring-boot:run
```

Service-1 starts on port 8082.

### Test Service-1

With Keycloak running, obtain an Alice token:

```bash
TOKEN=$(./scripts/get-token.sh alice 'Alice@12345' 2>/dev/null)
```

Request records without a token:

```bash
curl -i http://localhost:8082/api/records
```

Expected: `401 Unauthorized`

Request records with a token:

```bash
curl -i \
  -H "Authorization: Bearer $TOKEN" \
  http://localhost:8082/api/records
```

Expected: `200 OK`

Create a record:

```bash
curl -i -X POST \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"text":"first note"}' \
  http://localhost:8082/api/records
```

Expected: `201 Created`

Try deleting a record as Alice:

```bash
curl -i -X DELETE \
  -H "Authorization: Bearer $TOKEN" \
  http://localhost:8082/api/records/1
```

Expected: `403 Forbidden`

Alice has the USER role and cannot delete records.

## Phase 3: API Gateway

**Technology:** Spring Cloud Gateway, Spring Security and WebFlux

**Port:** 8080

Phase 3 introduces an API Gateway that acts as the entry point for protected resource services.

### Features

- JWT signature validation
- Token expiration validation
- Issuer validation against Keycloak
- Realm-role-based authorization
- Default-deny routing
- Public health endpoint
- Per-IP and per-user rate limiting
- Bearer token forwarding to Service-1
- Independent JWT validation by Service-1

### Access rules

The Gateway allows authenticated users with the USER, ADMIN or AUDITOR roles to access the configured Service-1 API routes.

The public health endpoint is:

```text
GET /service-1/api/health
```

Protected resource routes include:

```text
/service-1/api/records
/service-1/api/records/{id}
```

Unrecognized routes and unauthorized access are denied by default.

### Rate limiting

The Gateway uses token-bucket rate limiting.

Default configuration:

| Setting | Value |
|---|---:|
| Bucket capacity | 20 requests |
| Refill rate | 10 requests/second |

Requests exceeding the available token capacity receive:

```text
429 Too Many Requests
```

### Run Gateway

From the project root:

```bash
cd gateway
mvn test
mvn spring-boot:run
```

Gateway runs on:

```text
http://localhost:8080
```

Keep Keycloak, PostgreSQL and Service-1 running.

### Gateway verification

The following checks have been performed against the running services:

| Test | Expected / observed result |
|---|---|
| Request without token | 401 Unauthorized |
| Alice GET records | 200 OK |
| Alice POST record | 201 Created |
| Unauthorized or unknown path | 403 Forbidden |
| Requests exceeding rate limit | 429 Too Many Requests |

A stricter temporary rate-limit configuration was used for live verification: the first five requests returned `200`, and subsequent requests returned `429`.

The normal application defaults remain capacity 20 and refill 10 requests/second.

### Automated tests

| Module | Tests passed |
|---|---:|
| Service-1 | 15 |
| Gateway | 16 |
| **Total** | **31** |

Both module test suites completed successfully.

## Phase 4: Policy Service

**Status:** Implementation present; execution and verification pending.

The `policy-service/` directory contains the Phase 4 implementation.

This phase will be executed and tested after reviewing its implementation and the instructions in the Phase 4 section.

Do not consider this phase complete until its build, tests and integration checks have been verified.

## Development and Security Notes

- Development passwords must not be reused outside the local environment.
- Never commit `.env` or other files containing secrets.
- `.gitignore` must remain configured to exclude environment files, build outputs and temporary test data.
- Keycloak `start-dev` mode is intended for local development.
- `sslRequired: none` is not appropriate for production.
- The current project is an academic prototype, not a production-ready security deployment.
- Service-1 independently validates tokens even when requests pass through the Gateway.

## Stop the Infrastructure

From the project root:

```bash
docker compose down
```

This stops the containers while preserving the database volume.

**Warning:** The following command permanently removes the Compose-managed volumes and their database data:

```bash
docker compose down -v
```

Use it only when you intentionally want to reset the local database.

## Git Versioning

The project uses Git for source control and milestone tracking.

### Phase 3 stable checkpoint

| Item | Value |
|---|---|
| Branch | `main` |
| Commit | `94f1b6a` |
| Tag | `phase-3-done` |
| Status | Pushed to GitHub |

Repository:

https://github.com/Prash-Mayank/Zero-Trust-Network-Security-Implementation

The `phase-3-done` tag identifies the stable Phase 3 checkpoint.
