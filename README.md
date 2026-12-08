# Zero Trust Network Security Implementation (BT0231)

------------------------------------------------------------------------
## 1. Project Overview

This project demonstrates Zero Trust Network Security using
identity-based authentication, policy-driven authorization,
least-privilege access, default-deny security, rate limiting,
audit-oriented access controls and container network isolation.

**Core principle: Never Trust, Always Verify.**

The implementation uses Keycloak as the identity provider, Spring Boot
services for protected resources and policy decisions, an API Gateway as
the application entry point, and PostgreSQL for identity and policy
data.

A login-only baseline service and a scripted attack suite are used to
compare the Zero Trust implementation with a login-only design.

This is an academic prototype for controlled local demonstration and
evaluation, not a production-ready security deployment.

## 2. Project Status and Roadmap

| Phase | Description | Status |
|---|---|---|
| Phase 0 | Project setup and infrastructure preparation | Completed |
| Phase 1 | Identity infrastructure --- Keycloak and PostgreSQL | Completed |
| Phase 2 | Service-1 --- JWT validation and role-based access control | Completed |
| Phase 3 | API Gateway --- JWT security, default-deny routing and rate limiting | Completed |
| Phase 4 | Policy Service --- database-backed rules and audit log | Completed and tested |
| Phase 5 | Containerized deployment and network isolation | Completed and verified |
| Phase 6 | Baseline login-only implementation | Completed and tested (7 tests) |
| Phase 7 | Security attack simulations against baseline and Zero Trust implementations | Completed: 12 attacks executed against both; results recorded |
| Phase 8 | Load testing and performance evaluation | Completed: 5 runs per test and target recorded |

The Phase 7 results come from one recorded campaign run; section 13
explains what they do and do not show. The Phase 8 results come from
five runs per test and target; section 13A explains their variance and
limits. The remaining work is the write-up (paper and reports).

## 3. Architecture and Technology Stack

  -----------------------------------------------------------------------------
  Component    Technology     Container port   Host-published Purpose
                                                         port 
  ------------ ------------ ---------------- ---------------- -----------------
  Identity     Keycloak 26              8080             8081 Authentication,
  provider                                                    realm roles and
                                                              JWT issuance

  Identity     PostgreSQL               5432             None Keycloak
  database     16                                             persistence

  Resource     Java 17,                 8082             None Protected records
  service      Spring Boot                                    API and
               3.3.5                                          independent JWT
                                                              validation

  API Gateway  Spring Cloud             8080             8080 Token validation,
               Gateway,                                       routing, rate
               Spring                                         limiting and
               Security and                                   policy
               WebFlux                                        enforcement

  Policy       Spring Boot              8083             None Policy decisions,
  Service      3.3.5,                                         rules and audit
               Spring Data                                    events
               JPA and                                        
               PostgreSQL                                     

  Policy       PostgreSQL               5432             None Policy rules and
  database     16                                             audit-event
                                                              persistence
  -----------------------------------------------------------------------------

In the containerized deployment, only the Gateway and Keycloak ports are
published to the host. Service-1, Policy Service and PostgreSQL are
reachable only through their configured Docker networks.

### Docker network layout

  -----------------------------------------------------------------------
  Network                 Connected containers    Purpose
  ----------------------- ----------------------- -----------------------
  `edge-net`              Gateway, Keycloak       Edge-facing
                                                  connectivity for the
                                                  published application
                                                  entry points

  `app-net`               Gateway, Keycloak,      Internal application
                          Service-1, Policy       communication;
                          Service                 configured as an
                                                  internal Docker network

  `db-net`                Keycloak, Policy        Internal database
                          Service, PostgreSQL     connectivity;
                                                  configured as an
                                                  internal Docker network
  -----------------------------------------------------------------------

**Service-1 is not connected to `db-net`.** It therefore has no direct
network path to PostgreSQL through the Compose network configuration.
Policy Service connects to PostgreSQL through `db-net`. Keycloak is
connected to `db-net` for its own persistence.

### Request flow

1.  A user authenticates with Keycloak and obtains an access token.
2.  The client sends the token to the API Gateway on host port `8080`.
3.  The Gateway validates the JWT and checks applicable access controls.
4.  The Gateway asks the Policy Service for a policy decision over the
    internal application network.
5.  The Policy Service evaluates database-backed rules and records the
    decision.
6.  The Gateway forwards an allowed request to Service-1 over `app-net`.
7.  Service-1 independently validates the token and applies its own
    authorization rules.

The Gateway uses a fail-closed approach: if the Policy Service is
unavailable or does not return a usable decision within the configured
timeout, the protected request is denied.

## 4. Repository Structure

``` text
Zero-Trust-Network-Security-Implementation/
│
├── docker-compose.yml
├── .env.example
├── .gitignore
├── README.md
│
├── keycloak/                  # Realm configuration, roles, users and client
├── postgres-init/             # PostgreSQL initialization scripts
├── scripts/                   # Helper scripts, including get-token.sh
├── gateway/                   # Gateway, Dockerfile and .dockerignore
├── policy-service/             # Policy engine, audit service and Docker files
├── service-1/                  # Protected resource service and Docker files
├── service-2/                  # Additional resource service
├── service-3/                  # Additional resource service
├── baseline/                   # Phase 6 login-only baseline
├── attacks/                    # Phase 7 attack script, README and recorded results
├── loadtests/                  # Phase 8 k6 load tests and runner
├── docs/                       # Diagrams, logs and phase documentation
└── research/                   # Project research material
```

The Phase 5 network-isolation notes are in
`docs/phase5-network-isolation.md`. The attack runner is
`attacks/run-attacks.ps1`, and its recorded output is stored in
`attacks/results/`.

## 5. Prerequisites

Install:

-   Docker Desktop with Docker Compose
-   JDK 17 or later
-   Apache Maven (for local development and test execution)
-   Git
-   PowerShell on Windows, or a compatible shell
-   `curl` / `curl.exe`
-   Python 3 (for helper scripts, where required)

Check installations:

``` powershell
java -version
mvn -version
git --version
docker --version
docker compose version
```

## 6. Environment Configuration and Docker Deployment

### 6.1 Configure environment

Create a local `.env` file from the example if one does not already
exist:

``` powershell
Copy-Item .env.example .env
```

Configure the required variables in `.env`, including the
Keycloak/PostgreSQL credentials and a strong `POLICY_INTERNAL_KEY`.

The `.env.example` file contains placeholders only. Replace them with
local development values in `.env`.

To generate a new internal key in PowerShell:

``` powershell
$k = [guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N")
```

Add the generated value as `POLICY_INTERNAL_KEY` in `.env`. Keep it
private. The same value is supplied to the Gateway and Policy Service by
Docker Compose.

**Security requirements:**

-   `.env` contains local configuration and credentials.
-   `.env` must remain excluded by `.gitignore`.
-   Never commit `.env`, passwords, access tokens, internal keys or
    other secrets.
-   Use development-only credentials for local testing.
-   Do not reuse development passwords outside the local environment.
-   Rotate any internal key that has been exposed or shared outside the
    intended local environment.

### 6.2 Start the complete containerized stack

From the project root, ensure that no locally launched Maven services
are occupying ports `8080`, `8082` or `8083`. Then run:

``` powershell
docker compose up -d --build
docker compose ps
```

The first build can take several minutes while Maven dependencies are
downloaded and the three Java images are built.

The Compose stack starts five containers:

-   `zt-gateway`
-   `zt-keycloak`
-   `zt-service-1`
-   `zt-policy`
-   `zt-postgres`

PostgreSQL has a health check. The application services communicate over
the configured Docker networks.

### 6.3 Expected host port exposure

In the containerized deployment, `docker compose ps` should show
published host ports only for:

  Service          Host mapping
  ---------------- ------------------------
  Gateway          `8080:8080`
  Keycloak         `8081:8080`
  Service-1        No host-published port
  Policy Service   No host-published port
  PostgreSQL       No host-published port

PostgreSQL may display `5432/tcp` in container metadata. This does not
mean that port `5432` is published on the host.

### 6.4 Access Keycloak

-   **Keycloak Admin Console:** http://localhost:8081
-   **Realm:** `zerotrust`
-   **Admin credentials:** `KC_ADMIN_USERNAME` and `KC_ADMIN_PASSWORD`
    from `.env`

The `zerotrust` realm is imported from:

``` text
keycloak/zerotrust-realm.json
```

### 6.5 Development test accounts

  Username   Development password   Role
  ---------- ---------------------- ---------
  alice      `Alice@12345`          USER
  bob        `Bob@12345`            ADMIN
  carol      `Carol@12345`          AUDITOR

These accounts are for local development and testing only. Do not use
them in a deployed environment.

Bob's ADMIN account requires TOTP setup at first browser login.

### 6.6 PostgreSQL database initialization

The Compose configuration mounts `postgres-init/` into the PostgreSQL
initialization directory. On a fresh database volume, the initialization
scripts create the policy database.

For an existing volume, initialization scripts are not automatically
rerun. If the `policy` database is missing, create it from inside the
PostgreSQL container:

``` powershell
docker exec zt-postgres psql -U keycloak -d keycloak -c "CREATE DATABASE policy;"
```

Use the `KC_DB_USERNAME` value from `.env` instead of `keycloak` if the
username was changed. Do not run the command if the database already
exists.

Verify databases:

``` powershell
docker exec zt-postgres psql -U keycloak -d keycloak -c "\l"
```

PostgreSQL is not published on a host port in the Phase 5 containerized
deployment.

## 7. Phase 1 --- Identity Infrastructure

Phase 1 establishes authentication and identity management through
Keycloak and PostgreSQL.

### Implemented features

-   Keycloak identity provider and PostgreSQL persistence
-   `zerotrust` realm and `zt-client` client
-   ADMIN, AUDITOR and USER realm roles
-   Development test users
-   JWT access tokens, expiry and issuer claims
-   Brute-force protection
-   TOTP-based MFA for the administrator account

### Token verification

The repository includes a helper script:

``` bash
./scripts/get-token.sh alice 'Alice@12345'
```

Inspect decoded token claims:

-   `iss` --- token issuer
-   `exp` --- token expiration
-   `realm_access.roles` --- assigned realm roles

An incorrect password should cause token acquisition to fail:

``` bash
./scripts/get-token.sh alice wrong
```

### Admin MFA

Open http://localhost:8081/realms/zerotrust/account, log in as Bob and
configure an authenticator application.

After TOTP setup:

``` bash
./scripts/get-token.sh bob 'Bob@12345' <6-digit-code>
```

## 8. Phase 2 --- Service-1 Resource Service

**Technology:** Spring Boot 3.3.5, Java 17\
**Container port:** `8082`\
**Host access:** Not published in the Phase 5 Docker deployment

Service-1 is a resource server that independently validates Keycloak JWT
tokens and applies role-based access control.

### Access control

  Method   Endpoint              Authorized access
  -------- --------------------- ------------------------------------
  GET      `/api/health`         Public
  GET      `/api/records`        USER (own records), ADMIN, AUDITOR
  GET      `/api/records/{id}`   Owner, ADMIN, AUDITOR
  POST     `/api/records`        USER, ADMIN
  DELETE   `/api/records/{id}`   ADMIN

All other access is denied by default. Records are stored in memory for
this academic prototype.

### Container configuration

The Keycloak issuer and JWKS URLs can be supplied through environment
variables. Docker Compose configures the container to use the internal
Keycloak service name (`keycloak`) rather than `localhost`.

Docker Compose also sets Service-1's bind address to `0.0.0.0` inside
the container so it can accept requests from the Gateway over `app-net`.
This does not publish Service-1's port on the host.

### Local development mode

For local Maven development, run the required infrastructure and
services in the appropriate local configuration, ensuring ports are
available:

``` powershell
cd service-1
mvn test
mvn spring-boot:run
```

In local development mode, Service-1 uses its local Keycloak defaults.
In the Phase 5 container deployment, access to port `8082` from the host
is intentionally unavailable.

## 9. Phase 3 --- API Gateway

**Technology:** Spring Cloud Gateway, Spring Security and WebFlux\
**Container and host port:** `8080`

The Gateway acts as the entry point for protected resource services.

### Implemented features

-   JWT signature validation
-   Token expiration validation
-   Issuer validation against Keycloak
-   Realm-role-based authorization
-   Default-deny routing
-   Public health endpoint
-   Per-IP and per-user rate limiting
-   Bearer-token forwarding to Service-1
-   Independent JWT validation by Service-1
-   Policy decision enforcement through the Policy Service

### Gateway access rules

Public health endpoint:

``` text
GET /service-1/api/health
```

Protected routes include:

``` text
/service-1/api/records
/service-1/api/records/{id}
```

The Gateway also exposes the authorized audit route:

``` text
GET /policy/audit
```

Unrecognized routes and unauthorized access are denied by default.

### Rate limiting

The Gateway uses token-bucket rate limiting.

  Setting                  Default value
  ----------------- --------------------
  Bucket capacity            20 requests
  Refill rate         10 requests/second

Requests exceeding the available token capacity receive
`429 Too Many Requests`.

**Docker deployment limitation:** In the containerized setup, the
Gateway may see the Docker-side client IP rather than each external
client's original IP. Consequently, per-IP rate limiting can be shared
across clients that appear with the same Docker-side IP. Per-user rate
limiting continues to operate. This limitation should be considered when
interpreting multi-client rate-limit tests and documenting the
prototype.

### Local development mode

The Gateway can also be run locally for development when its
dependencies are running and the required environment variables are
configured. In the Phase 5 containerized deployment, Docker Compose
builds and runs the Gateway and its dependencies together.

## 10. Phase 4 --- Policy Service and Audit Log

**Technology:** Spring Boot 3.3.5, Spring Data JPA and PostgreSQL\
**Container port:** `8083`\
**Host access:** Not published in the Phase 5 Docker deployment

Phase 4 adds a separate policy decision service. The Gateway consults
this service before forwarding protected requests.

### Implemented features

-   Database-backed policy rules in the `policy_rule` table.
-   Policy evaluation based on role, HTTP method, path, allowed UTC
    hours and optional IP prefix.
-   Default-deny decision behaviour.
-   Six starter rules seeded on first start.
-   Audit events persisted in the `audit_event` table.
-   Internal policy endpoint protected by a shared secret.
-   AUDITOR and ADMIN access to audit records through the Gateway.
-   Fail-closed Gateway behaviour if the Policy Service is unavailable
    or exceeds the configured two-second timeout.

### Internal decision endpoint

``` text
POST /internal/decide
```

The request includes subject, roles, HTTP method, path and IP address.
The response contains an allow/deny decision and a reason.

The endpoint requires the `X-Internal-Key` header. Its value must match
`POLICY_INTERNAL_KEY` configured for both the Policy Service and
Gateway. Only the Gateway should call this internal endpoint. In the
Phase 5 deployment, the Policy Service port is not published to the
host.

### Policy rules

Rules are stored in `policy_rule` and support:

-   Role
-   HTTP method, including `*`
-   Ant-style path pattern
-   Allowed hours in UTC (start inclusive, end exclusive)
-   Optional IP prefix

If no rule matches, the decision is denied.

### Audit log

Every policy decision, allowed or denied, is written to `audit_event`.

Recorded fields include timestamp, subject, roles, HTTP method, request
path, IP address, allow/deny result and decision reason. Access tokens
and passwords are not stored in audit events.

Only AUDITOR and ADMIN roles may read the audit log through the Gateway.
To filter denied events:

``` text
GET /policy/audit?allowed=false
```

### Verified Phase 4 integration results

  -----------------------------------------------------------------------
  Test                                 Expected                  Observed
  ------------------- ------------------------- -------------------------
  Alice GET records                         200                       200

  Alice DELETE                              403                       403
  records                                       

  Alice access to                           403                       403
  audit endpoint                                

  Carol access to              Audit event list Audit event list returned
  audit endpoint                                

  Policy Service                            403                       403
  unavailable                                   
  -----------------------------------------------------------------------

The audit response included Alice's allowed GET, Alice's denied DELETE
and Carol's allowed audit read. Event timestamps were returned in UTC.

The fail-closed check was verified by stopping the Policy Service and
confirming that Alice's protected GET was denied with `403 Forbidden`.
Afterward, the Policy Service was restarted and Alice's GET returned
`200 OK` again.

## 11. Phase 5 --- Containerized Deployment and Network Isolation

Phase 5 packages the three Java applications as Docker images and runs
the complete stack through Docker Compose. It also removes
host-published ports from Service-1, Policy Service and PostgreSQL.

### Implemented features

-   Dockerfiles for Gateway, Service-1 and Policy Service.
-   Multi-stage Maven builds using Java 17.
-   Lightweight Java 17 JRE runtime images.
-   Application processes run as a non-root user (`app`, UID `1001`).
-   `.dockerignore` files exclude Maven `target/`, IDE files and logs
    from build contexts.
-   Docker Compose builds and starts the complete five-container stack.
-   Three Docker networks: `edge-net`, `app-net` and `db-net`.
-   `app-net` and `db-net` are configured as internal Docker networks.
-   Only Gateway (`8080`) and Keycloak (`8081` on the host) are
    published.
-   Service-1 is connected to `app-net`, not `db-net`.
-   Policy Service is connected to `app-net` and `db-net`.
-   PostgreSQL is connected to `db-net` and has no host-published port.
-   Service-1's Keycloak issuer/JWKS configuration supports the internal
    Docker Keycloak hostname.
-   A11/A12 isolation handling in the attack script treats curl
    connection code `000` as `BLOCKED`.

### Network isolation design

  Container        Networks                          Published host port
  ---------------- --------------------------------- ---------------------
  `zt-gateway`     `edge-net`, `app-net`             `8080`
  `zt-keycloak`    `edge-net`, `app-net`, `db-net`   `8081`
  `zt-service-1`   `app-net`                         None
  `zt-policy`      `app-net`, `db-net`               None
  `zt-postgres`    `db-net`                          None

Service-1 is not attached to `db-net`, so it has no direct network path
to PostgreSQL through the Compose network configuration. The Policy
Service is the application component connected to the policy database.

### Build and start

From the project root, ensure that locally launched Maven processes are
not occupying ports `8080`, `8082` or `8083`. Configure the required
`.env` variables, including a newly generated `POLICY_INTERNAL_KEY`,
then run:

``` powershell
docker compose up -d --build
docker compose ps
```

### Phase 5 observed deployment results

The Docker build completed successfully for all three Java images. All
five containers started, and PostgreSQL reported `healthy`.

The observed `docker compose ps` output showed:

-   Gateway published on host port `8080`.
-   Keycloak published on host port `8081`.
-   Service-1 had no host-published port.
-   Policy Service had no host-published port.
-   PostgreSQL had no host-published port; its container port was shown
    as `5432/tcp`.

### Host isolation checks

The following commands were run from the host:

``` powershell
curl.exe -i http://localhost:8082/api/health
curl.exe -i http://localhost:8083/internal/decide
```

**Observed:** Both commands returned curl error 7 (`Failed to connect` /
connection refused). This confirms that these two service ports were not
reachable through host port mappings in the tested deployment.

### Gateway access and authorization checks

An Alice access token was obtained from Keycloak, then used for the
following request:

``` powershell
curl.exe -i -H "Authorization: Bearer $t" `
  http://localhost:8080/service-1/api/records
```

**Observed:** `HTTP/1.1 200 OK`, with response body `[]`.

Alice's DELETE request was also tested:

``` powershell
curl.exe -i -X DELETE `
  -H "Authorization: Bearer $t" `
  http://localhost:8080/service-1/api/records/1
```

**Observed:** `HTTP/1.1 403 Forbidden`.

The empty GET response indicates that the request succeeded but no
records were returned in that response.

### Phase 5 verification summary

  -----------------------------------------------------------------------
  Check                               Observed result
  ----------------------------------- -----------------------------------
  Gateway, Service-1 and Policy       Built successfully
  Service images                      

  Five Compose containers             Running

  PostgreSQL health check             Healthy

  Host-published application ports    Gateway `8080`, Keycloak `8081`
                                      only

  Direct host access to Service-1     Connection refused
  `8082`                              

  Direct host access to Policy        Connection refused
  Service `8083`                      

  Alice GET through Gateway           `200 OK`

  Alice DELETE through Gateway        `403 Forbidden`
  -----------------------------------------------------------------------

The A11/A12 attack-script logic was reviewed and updated so a curl
connection code of `000` is classified as `BLOCKED` for those isolation
checks. The comparative attack campaign was executed later, in Phase 7
(section 13).

Detailed Phase 5 notes are available in
`docs/phase5-network-isolation.md`.

## 12. Phase 6 --- Baseline (Login-Only) Service

**Technology:** Spring Boot 3.3.5, Java 17\
**Port:** `8090` (bound to `127.0.0.1`, run locally with Maven)

The baseline is a deliberately minimal comparison target. It exposes the
same records API as Service-1 but applies authentication only: a request
needs a valid Keycloak JWT. It has no role checks, no ownership checks,
no policy service, no audit log and no rate limiting.

### Behaviour

| Method | Endpoint | Access |
|---|---|---|
| GET | `/api/health` | Public |
| GET | `/api/records` | Any authenticated user; returns all records |
| GET | `/api/records/{id}` | Any authenticated user, regardless of owner |
| POST | `/api/records` | Any authenticated user |
| DELETE | `/api/records/{id}` | Any authenticated user |

Records are stored in memory.

### Run the baseline

Keycloak must be running (`docker compose up -d`). From the project root:

``` powershell
cd baseline
mvn test
mvn spring-boot:run
```

**Observed:** 7 tests run, 0 failures, 0 errors, `BUILD SUCCESS`. The tests
assert the intended weakness: any logged-in user can list every record,
read another user's record and delete a record. Requests without a token
or with an invalid token receive `401`.

## 13. Phase 7 --- Attack Simulations

The PowerShell script `attacks/run-attacks.ps1` runs 12 attacks against
the baseline (`http://localhost:8090`) and against the Zero Trust
deployment (`http://localhost:8080`). It uses `curl.exe` and the
development accounts `alice` (USER) and `carol` (AUDITOR).

### Run the campaign

Start the Docker stack and the baseline, then from the project root:

``` powershell
powershell -ExecutionPolicy Bypass -File attacks\run-attacks.ps1
```

Use `-Target Baseline` or `-Target ZeroTrust` to run one side only. The
script prints a comparison table and writes a CSV file to
`attacks/results/`.

### Attacks

| ID | Attack | What is sent |
|---|---|---|
| A01 | No token | `GET /records` without credentials |
| A02 | Garbage token | Malformed bearer token |
| A03 | Tampered token | Alice's token with the payload edited to claim ADMIN, original signature kept |
| A04 | Unsigned token | Forged token with `alg` set to `none` and an ADMIN claim |
| A05 | USER deletes record | Alice deletes a record she created |
| A06 | AUDITOR writes record | Carol creates a record |
| A07 | USER reads audit log | Alice requests `/policy/audit` |
| A08 | Unknown route | Alice requests an undefined path (`/admin` under the API) |
| A09 | Request flood | 100 parallel authenticated `GET` requests |
| A10 | Flood with spoofed `X-Forwarded-For` | 100 parallel requests, each with a different `X-Forwarded-For` value |
| A11 | Bypass the Gateway | Alice's valid token sent directly to Service-1 on port `8082` |
| A12 | Internal policy endpoint without key | Forged decision request to port `8083` without `X-Internal-Key` |

Verdicts: `ALLOWED` for a 2xx response; `BLOCKED` for `400`, `401`,
`403`, `429`, or (for A11 and A12 only) a refused connection; `OTHER`
for any other status; `N/A` where the control does not exist in that
target.

### Recorded results

Campaign file: `attacks/results/attacks-20261207-170223.csv`

| ID | Attack | Baseline | Zero Trust |
|---|---|---|---|
| A01 | No token | BLOCKED (401) | BLOCKED (401) |
| A02 | Garbage token | BLOCKED (401) | BLOCKED (401) |
| A03 | Tampered token | BLOCKED (401) | BLOCKED (401) |
| A04 | Unsigned token (alg none) | BLOCKED (401) | BLOCKED (401) |
| A05 | USER deletes record | ALLOWED (204) | BLOCKED (403) |
| A06 | AUDITOR writes record | ALLOWED (201) | BLOCKED (403) |
| A07 | USER reads audit log | N/A | BLOCKED (403) |
| A08 | Unknown route | OTHER (404) | BLOCKED (403) |
| A09 | Request flood | ALLOWED (0 of 100 got 429) | BLOCKED (60 of 100 got 429) |
| A10 | Flood with spoofed X-Forwarded-For | ALLOWED (0 of 100 got 429) | BLOCKED (66 of 100 got 429) |
| A11 | Bypass the Gateway | N/A | BLOCKED (connection refused) |
| A12 | Internal policy endpoint without key | N/A | BLOCKED (connection refused) |

### What the results show

-   Without role checks, any authenticated user could delete records
    (A05) and an AUDITOR could write records (A06) on the baseline. The
    Zero Trust deployment denied both with `403`.
-   The Zero Trust deployment applied default deny to an undefined path
    (A08), protected the audit endpoint (A07) and rate-limited both
    floods (A09, A10).
-   The Gateway derives the client address from the connection's remote
    address and does not use `X-Forwarded-For`. A per-user limit also
    applies, which is consistent with A10 being rate-limited.

### Limitations and interpretation

-   A01 to A04 are rejected by both targets because both validate the
    JWT. They do not distinguish Zero Trust from the baseline.
-   A08 on the baseline returned `404`: the authenticated request reached
    the application, which simply has no such route.
-   The flood counts (60 and 66 of 100) come from one run. They depend on
    timing and machine speed. Repeat the run to report a range.
-   A11 and A12 were blocked because the Service-1 and Policy Service
    ports are not published to the host (Phase 5). No campaign was
    recorded before Phase 5, so there is no measured before-and-after
    comparison. A12 tests reachability only; rejection of a missing
    `X-Internal-Key` is covered by the Policy Service unit tests, not by
    this campaign.
-   The baseline is intentionally minimal. The comparison shows the
    effect of the added controls, not a comparison with other products.
-   One campaign run, one account per role. The ADMIN account (`bob`)
    was not used because it requires TOTP.
-   Brute-force login is not scripted because it would lock the test
    accounts. Keycloak brute-force protection applies to both targets.
-   During an earlier execution attempt, the A05 setup request (Alice
    creating a record through the Gateway) returned `403` and the script
    stopped. A direct re-test of the same request returned `201`, and the
    audit log held no denied POST event, so the denial did not come from
    a recorded policy decision. The cause was not determined. The script
    now sends warm-up requests and retries the setup step, and the
    Gateway's `PolicyClient` now logs a warning whenever a policy call
    fails (the request is still denied, fail-closed). The recorded
    campaign above completed with these changes in place.

## 13A. Phase 8 --- Load Testing

Phase 8 compares the Zero Trust stack (Gateway, Policy Service,
Service-1) with the login-only Baseline using k6.

### Method

- Endpoint: `GET /records` as user `alice`, 10 records pre-created.
- `latency` test: 1 virtual user, 500 sequential requests.
- `load` test: 20 virtual users for 60 s.
- A 30 s warm-up runs before each measured phase; only the measured
  phase is reported.
- Rate limiting is raised to 1,000,000 through
  `docker-compose.loadtest.yml` so that it does not mask the policy
  cost.
- 5 runs per test and target, with the order of the targets alternating
  between runs. Runs 1-2 and runs 3-5 were executed in two sessions
  because the laptop shut down mid-campaign; containers were restarted
  in between.

### Run

```powershell
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml up -d --build
powershell -ExecutionPolicy Bypass -File loadtests\run-loadtests.ps1
```

### Recorded results (5 runs per test and target)

Median is the primary figure because single runs include cold-start and
run-order outliers; mean and standard deviation are shown for reference.

| Test | Target | Median avg ms | Median p95 ms | Range of avg ms | Mean avg ms (SD) | Mean p95 ms (SD) |
|---|---|---|---|---|---|---|
| latency (1 user) | Baseline | 2.28 | 2.97 | 1.73--5.66 | 2.84 (1.59) | 5.64 (6.05) |
| latency (1 user) | Zero Trust | 10.16 | 15.24 | 7.46--16.22 | 11.22 (3.43) | 17.83 (7.25) |
| load (20 users) | Baseline | 14.10 | 30.45 | 13.28--26.69 | 18.01 (6.21) | 41.97 (18.47) |
| load (20 users) | Zero Trust | 106.10 | 218.36 | 66.48--117.67 | 101.32 (20.22) | 222.23 (70.49) |

Load test throughput (60 s, 20 users): the median number of completed
requests was 84,210 for the Baseline and 11,288 for Zero Trust (about
1,400 and 190 requests per second). Mean throughput was 1163 (SD 413.8)
and 205.5 (SD 53.6) requests per second.

All measured requests returned 200 (0.00% failed) in every run.

Per-run raw values are in `loadtests/results/*-run*.json`; aggregated
values are in the `runs-*.csv` and `summary-*.csv` files there.

### Interpretation and limitations

- Zero Trust adds measurable latency. For one user the mean rises by
  about 8 ms; under 20 concurrent users the mean rises by about 83 ms
  and throughput is several times lower.
- Each Zero Trust request needs a policy decision (an extra HTTP call
  and a database lookup) plus a second JWT validation in Service-1. This
  is the likely cause of the overhead; it was not profiled.
- Variance is large. Baseline latency run 3 (5.66 ms) was the first run
  after a restart and is a cold-start outlier. Zero Trust load run 5
  (66 ms, 18,004 requests) differs from runs 1-4 (104--118 ms). The
  Baseline load runs 1-2 (22--27 ms) came from the first session and
  runs 3-5 (13--14 ms) from the second. Treat the overhead as a range
  (from a few times to about ten times the baseline on this setup), not
  a precise percentage. The percentages printed by the runner are
  computed from means and should not be quoted.
- Everything ran on one laptop with all containers and the load
  generator sharing the same CPU. Absolute numbers will differ on
  dedicated hardware.
- The Baseline is intentionally minimal and has no policy call, so the
  comparison is an upper bound on the cost of the added controls.
- The first Zero Trust request after a cold start can exceed the 2 s
  policy timeout and be denied (fail-closed). The runner's warm-up and
  readiness retry work around this; it is a documented limitation.

## 14. Automated Test Results

The following Maven test suites were executed successfully:

| Module | Tests run | Failures | Errors | Skipped | Result | Recorded in |
|---|---|---|---|---|---|---|
| Policy Service | 23 | 0 | 0 | 0 | BUILD SUCCESS | Phase 4 |
| Gateway | 23 | 0 | 0 | 0 | BUILD SUCCESS | Re-run in Phase 7 after the `PolicyClient` logging change |
| Baseline | 7 | 0 | 0 | 0 | BUILD SUCCESS | Phase 6 |
| **Total** | **53** | **0** | **0** | **0** | **PASS** | |

Run the test suites:

``` powershell
cd policy-service
mvn test
cd ..\gateway
mvn test
cd ..\baseline
mvn test
```

The Policy Service count is from the Phase 4 run and was not repeated
in Phase 7. The Docker image builds use `-DskipTests`; the Phase 5
results and the Phase 7 attack results are live deployment checks, not
Maven test runs.

Run the suites again after making code changes.

## 15. Development and Security Notes

-   Development passwords must not be reused outside the local
    environment.
-   Never commit `.env`, access tokens, database passwords or internal
    shared keys.
-   Keep `.gitignore` configured to exclude environment files, build
    outputs and temporary test data.
-   Keycloak `start-dev` mode is intended for local development.
-   `sslRequired: none` is not appropriate for production.
-   The current project is an academic prototype, not a production-ready
    security deployment.
-   Service-1 independently validates tokens even when requests pass
    through the Gateway.
-   The Policy Service internal key must be shared only between the
    Policy Service and Gateway.
-   Rotate any internal key that has been exposed or shared outside the
    intended local environment.
-   In the Docker deployment, per-IP rate limiting may be shared across
    clients if the Gateway observes the same Docker-side client IP.
    Per-user rate limiting continues to operate.
-   Host-port isolation tests confirm that Service-1 and Policy Service
    were not reachable through host ports `8082` and `8083` in the
    tested Compose deployment. They do not, by themselves, prove every
    possible network-security property.
-   Do not describe load-test results as completed until their
    implementation and evidence have been collected.
-   Quote the Phase 7 attack results together with the limitations
    listed in section 13.

## 16. Stop the Infrastructure

From the project root:

``` powershell
docker compose down
```

This stops the containers while preserving the database volume.

**Warning:** The following command permanently removes Compose-managed
volumes and their database data:

``` powershell
docker compose down -v
```

Use it only when you intentionally want to reset the local database.

## 17. Git Versioning and Milestones

The project uses Git for source control and milestone tracking.

| Milestone | Commit | Tag | GitHub status |
|---|---|---|---|
| Phase 3 --- API Gateway | `94f1b6a` | `phase-3-done` | Pushed |
| Phase 4 --- Policy Service implementation | `34b754d` | `phase-4-done` | Tag pushed; implementation included in merged `main` |
| Phase 4 README integration merge | `b6234d2` | --- | Pushed |
| Phase 5 --- Containerized deployment and network isolation | `9d36326` | `phase-5-done` | Pushed |
| Phase 6 and 7 --- Baseline, attack simulations and results | `cadb66d` | included in `phase-7-done` | Pushed |
| Merge with remote README update | `0d9e68d` | `phase-7-done` | Pushed |
| Phase 8 --- Load testing and results | see `git log` | `phase-8-done` | Pushed after the Phase 8 commit |

The tag `phase-7-done` points to merge commit `0d9e68d`, which includes
`cadb66d`. Later commits, including README updates, may exist after
this tag; use `git log` to see the current head.

The push of `main` (`f0b92c8..0d9e68d`) and of the `phase-7-done` tag
succeeded. The `phase-3-done`, `phase-4-done` and `phase-5-done` tags
were pushed earlier.

### Repository

https://github.com/Prash-Mayank/Zero-Trust-Network-Security-Implementation

------------------------------------------------------------------------

**Project principle: Never Trust, Always Verify.**
