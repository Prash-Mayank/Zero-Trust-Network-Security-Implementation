# Zero Trust Network Security Implementation (BT0231)

**Capstone Project --- Galgotias University \| Academic Year
2026--2027**

  ---------------------------------------------------------------------------------------------------
  Project detail         Information
  ---------------------- ----------------------------------------------------------------------------
  Project ID             BT0231

  Team                   Aman Dixit, Mayank Prashar

  Project Guide          Mr. Manish Pandey

  Repository             https://github.com/Prash-Mayank/Zero-Trust-Network-Security-Implementation
  ---------------------------------------------------------------------------------------------------

## 1. Project Overview

This project demonstrates Zero Trust Network Security using
identity-based authentication, policy-driven authorization,
least-privilege access, default-deny security, rate limiting and
audit-oriented access controls.

**Core principle: Never Trust, Always Verify.**

The implementation uses Keycloak as the identity provider, Spring Boot
services for protected resources and policy decisions, an API Gateway as
the application entry point, and PostgreSQL for identity and policy
data.

This is an academic prototype for controlled local demonstration and
evaluation, not a production-ready security deployment.

## 2. Project Status and Roadmap

  -----------------------------------------------------------------------
  Phase                   Description             Status
  ----------------------- ----------------------- -----------------------
  Phase 0                 Project setup and       Completed
                          infrastructure          
                          preparation             

  Phase 1                 Identity infrastructure Completed
                          --- Keycloak and        
                          PostgreSQL              

  Phase 2                 Service-1 --- JWT       Completed
                          validation and          
                          role-based access       
                          control                 

  Phase 3                 API Gateway --- JWT     Completed
                          security, default-deny  
                          routing and rate        
                          limiting                

  Phase 4                 Policy Service ---      Completed and tested
                          database-backed rules   
                          and audit log           

  Phase 5                 Additional Zero Trust   Planned
                          security enhancements,  
                          including network       
                          isolation               

  Phase 6                 Baseline login-only     Planned
                          implementation          

  Phase 7                 Security attack         Planned
                          simulations against     
                          baseline and Zero Trust 
                          implementations         

  Phase 8                 Load testing and        Planned
                          performance evaluation  
  -----------------------------------------------------------------------

Phases 5--8 are future work. Their results must be recorded only after
implementation and testing.

## 3. Architecture and Technology Stack

  ----------------------------------------------------------------------
  Component       Technology                      Port Purpose
  --------------- --------------- -------------------- -----------------
  Identity        Keycloak 26                     8081 Authentication,
  provider                                             realm roles and
                                                       JWT issuance

  Identity        PostgreSQL 16    Container port 5432 Keycloak
  database                                             persistence

  Resource        Java 17, Spring                 8082 Protected records
  service         Boot 3.3.5                           API and
                                                       independent JWT
                                                       validation

  API Gateway     Spring Cloud                    8080 Token validation,
                  Gateway, Spring                      routing, rate
                  Security and                         limiting and
                  WebFlux                              policy
                                                       enforcement

  Policy Service  Spring Boot                     8083 Policy decisions,
                  3.3.5, Spring                        rules and audit
                  Data JPA and                         events
                  PostgreSQL                           

  Policy database PostgreSQL       Container port 5432 Policy rules and
                                                       audit-event
                                                       persistence
  ----------------------------------------------------------------------

Docker Compose runs the infrastructure containers. Spring Boot
applications are run locally during development using Maven.

### Request flow

1.  A user authenticates with Keycloak and obtains an access token.
2.  The client sends the token to the API Gateway.
3.  The Gateway validates the JWT and checks applicable access controls.
4.  The Gateway asks the Policy Service for a policy decision.
5.  The Policy Service evaluates database-backed rules and records the
    decision.
6.  The Gateway forwards an allowed request to Service-1.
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
├── keycloak/                 # Realm configuration, roles, users and client
├── scripts/                  # Helper scripts, including get-token.sh
├── gateway/                  # Phase 3 and Phase 4 Gateway implementation
├── policy-service/           # Phase 4 policy engine and audit service
├── postgres-init/             # PostgreSQL initialization scripts
├── service-1/                # Phase 2 protected resource service
├── service-2/                # Additional resource service
├── service-3/                # Additional resource service
├── baseline/                 # Phase 6 login-only baseline (planned)
├── attacks/                  # Phase 7 attack simulations (planned)
├── loadtests/                # Phase 8 load tests (planned)
└── docs/                     # Diagrams, logs and screenshots
```

Future-phase directories and files may be added as those phases are
implemented.

## 5. Prerequisites

Install:

-   Docker Desktop
-   JDK 17 or later
-   Apache Maven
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

## 6. Environment Configuration and Infrastructure

### 6.1 Configure environment

Create a local `.env` file from the example:

``` powershell
Copy-Item .env.example .env
```

Configure the required variables in `.env`, including
Keycloak/PostgreSQL credentials used by Compose.

**Security requirements:**

-   `.env` contains local configuration and credentials.
-   `.env` must remain excluded by `.gitignore`.
-   Never commit `.env`, passwords, access tokens, internal keys or
    other secrets.
-   Use development-only credentials for local testing.
-   Do not reuse development passwords outside the local environment.

### 6.2 Start infrastructure

From the project root:

``` powershell
docker compose up -d
docker compose ps
```

Check PostgreSQL:

``` powershell
docker exec zt-postgres pg_isready -U keycloak
```

View Keycloak logs:

``` powershell
docker compose logs -f keycloak
```

### 6.3 Access Keycloak

-   **Keycloak Admin Console:** http://localhost:8081
-   **Realm:** `zerotrust`
-   **Admin credentials:** `KC_ADMIN_USERNAME` and `KC_ADMIN_PASSWORD`
    from `.env`

The `zerotrust` realm is imported from:

``` text
keycloak/zerotrust-realm.json
```

### 6.4 Development test accounts

  Username   Development password   Role
  ---------- ---------------------- ---------
  alice      Alice@12345            USER
  bob        Bob@12345              ADMIN
  carol      Carol@12345            AUDITOR

These accounts are for local development and testing only. Do not use
them in a deployed environment.

Bob's ADMIN account requires TOTP setup at first browser login.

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
**Port:** `8082`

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

### Run Service-1

From the project root:

``` powershell
cd service-1
mvn test
mvn spring-boot:run
```

Service-1 starts on port `8082`.

### Direct Service-1 checks

Without a token:

``` bash
curl -i http://localhost:8082/api/records
```

Expected: `401 Unauthorized`.

With a valid token:

``` bash
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8082/api/records
```

Expected: `200 OK`.

Create a record:

``` bash
curl -i -X POST \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"text":"first note"}' \
  http://localhost:8082/api/records
```

Expected: `201 Created`.

Try deleting as Alice:

``` bash
curl -i -X DELETE \
  -H "Authorization: Bearer $TOKEN" \
  http://localhost:8082/api/records/1
```

Expected: `403 Forbidden`, because Alice has the USER role and cannot
delete records.

## 9. Phase 3 --- API Gateway

**Technology:** Spring Cloud Gateway, Spring Security and WebFlux\
**Port:** `8080`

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

Unrecognized routes and unauthorized access are denied by default.

### Rate limiting

The Gateway uses token-bucket rate limiting.

  Setting                  Default value
  ----------------- --------------------
  Bucket capacity            20 requests
  Refill rate         10 requests/second

Requests exceeding the available token capacity receive
`429 Too Many Requests`.

### Run Gateway

``` powershell
cd gateway
mvn test
mvn spring-boot:run
```

Gateway runs at http://localhost:8080.

Keep Keycloak, PostgreSQL and Service-1 running.

### Live Gateway verification

The following checks were performed against the running services:

  Test                            Observed result
  ------------------------------- -----------------------
  Request without token           401 Unauthorized
  Alice GET records               200 OK
  Alice POST record               201 Created
  Unauthorized or unknown path    403 Forbidden
  Requests exceeding rate limit   429 Too Many Requests

A stricter temporary rate-limit configuration was used for live
verification: the first five requests returned `200`, and subsequent
requests returned `429`. The normal application defaults remain capacity
20 and refill 10 requests/second.

Example PowerShell checks:

``` powershell
$r = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8081/realms/zerotrust/protocol/openid-connect/token `
  -Body @{
    client_id='zt-client'
    grant_type='password'
    username='alice'
    password='Alice@12345'
  }

$t = $r.access_token

# No token: expected 401
curl.exe -i http://localhost:8080/service-1/api/records

# Alice GET: expected 200
curl.exe -i -H "Authorization: Bearer $t" `
  http://localhost:8080/service-1/api/records

# Alice POST: expected 201
Set-Content body.json '{"text":"via gateway"}'
curl.exe -i -X POST `
  -H "Authorization: Bearer $t" `
  -H "Content-Type: application/json" `
  -d "@body.json" `
  http://localhost:8080/service-1/api/records

# Unknown path: expected 403
curl.exe -i -H "Authorization: Bearer $t" `
  http://localhost:8080/other
```

Rate-limit check:

``` powershell
1..30 | ForEach-Object {
  (curl.exe -s -o NUL -w "%{http_code}" `
    -H "Authorization: Bearer $t" `
    http://localhost:8080/service-1/api/records)
  " "
}
```

**Network-isolation note:** Service-1 on port `8082` remains directly
reachable on the host until the planned network-isolation work is
implemented.

## 10. Phase 4 --- Policy Service and Audit Log

**Technology:** Spring Boot 3.3.5, Spring Data JPA and PostgreSQL\
**Port:** `8083`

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
Gateway. Only the Gateway should call this internal endpoint.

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

The Gateway exposes:

``` text
GET /policy/audit
```

Only AUDITOR and ADMIN roles may read the audit log. To filter denied
events:

``` text
GET /policy/audit?allowed=false
```

### One-time database setup

The PostgreSQL container publishes port `5432` on `127.0.0.1`. A fresh
volume can create the `policy` database through the initialization
configuration.

For an existing volume, create the database manually if it does not
already exist:

``` powershell
docker exec zt-postgres psql -U keycloak -d keycloak -c "CREATE DATABASE policy;"
```

Use the `KC_DB_USERNAME` value from `.env` instead of `keycloak` if the
username was changed. If the database already exists, do not create it
again.

Verify:

``` powershell
docker exec zt-postgres psql -U keycloak -d keycloak -c "\l"
```

### Run Policy Service

``` powershell
cd policy-service
mvn test
```

Set the database password from `.env` and generate a strong internal
key. Do not commit or publish either value.

``` powershell
$line = Get-Content ..\.env |
  Where-Object { $_ -match '^KC_DB_PASSWORD=' } |
  Select-Object -First 1

if (-not $line) {
  throw "KC_DB_PASSWORD not found in .env"
}

$env:POLICY_DB_PASSWORD = ($line -replace '^KC_DB_PASSWORD=', '').Trim().Trim('"').Trim("'")
$env:POLICY_INTERNAL_KEY = [guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N")
```

Keep the generated key available privately for the Gateway terminal.
Start the Policy Service:

``` powershell
mvn spring-boot:run
```

Wait for the startup message indicating that `PolicyServiceApplication`
has started.

### Run Gateway with the same internal key

Open another PowerShell terminal:

``` powershell
cd gateway
$env:POLICY_INTERNAL_KEY = "PASTE_THE_SAME_LOCALLY_GENERATED_KEY"
mvn spring-boot:run
```

The internal key must match exactly. If the key changes, restart both
applications with the matching value.

### Phase 4 live integration checks

With Keycloak, PostgreSQL, Service-1, Policy Service and Gateway
running, obtain Alice's token:

``` powershell
$r = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8081/realms/zerotrust/protocol/openid-connect/token `
  -Body @{
    client_id='zt-client'
    grant_type='password'
    username='alice'
    password='Alice@12345'
  }

$t = $r.access_token
```

Alice GET records --- expected `200 OK`:

``` powershell
curl.exe -i -H "Authorization: Bearer $t" `
  http://localhost:8080/service-1/api/records
```

Alice DELETE --- expected `403 Forbidden`:

``` powershell
curl.exe -i -X DELETE `
  -H "Authorization: Bearer $t" `
  http://localhost:8080/service-1/api/records/1
```

Alice audit access --- expected `403 Forbidden`:

``` powershell
curl.exe -i -H "Authorization: Bearer $t" `
  http://localhost:8080/policy/audit
```

Obtain Carol's AUDITOR token and read the audit log:

``` powershell
$c = (Invoke-RestMethod -Method Post `
  -Uri http://localhost:8081/realms/zerotrust/protocol/openid-connect/token `
  -Body @{
    client_id='zt-client'
    grant_type='password'
    username='carol'
    password='Carol@12345'
  }).access_token

curl.exe -i -H "Authorization: Bearer $c" `
  http://localhost:8080/policy/audit
```

Filter denied events:

``` powershell
curl.exe -i -H "Authorization: Bearer $c" `
  "http://localhost:8080/policy/audit?allowed=false"
```

### Verified Phase 4 results

  ---------------------------------------------------------------------
  Test                                Expected                 Observed
  ------------------- ------------------------ ------------------------
  Alice GET records                        200                      200

  Alice DELETE                             403                      403
  records                                      

  Alice access to                          403                      403
  audit endpoint                               

  Carol access to             Audit event list         Audit event list
  audit endpoint                                               returned

  Policy Service                           403                      403
  unavailable                                  
  ---------------------------------------------------------------------

The audit response included Alice's allowed GET, Alice's denied DELETE
and Carol's allowed audit read. Event timestamps were returned in UTC.

The fail-closed check was verified by stopping the Policy Service and
confirming that Alice's protected GET was denied with `403 Forbidden`.
Afterward, the Policy Service was restarted and Alice's GET returned
`200 OK` again.

## 11. Automated Test Results

The following Maven test suites were executed successfully:

  Module             Tests run   Failures   Errors   Skipped Result
  ---------------- ----------- ---------- -------- --------- ---------------
  Policy Service            23          0        0         0 BUILD SUCCESS
  Gateway                   23          0        0         0 BUILD SUCCESS
  **Total**             **46**      **0**    **0**     **0** **PASS**

Run Policy Service tests:

``` powershell
cd policy-service
mvn test
```

Run Gateway tests:

``` powershell
cd ..\gateway
mvn test
```

These counts represent the recorded Phase 4 test runs. Run the suites
again after making code changes.

## 12. Development and Security Notes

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
-   Do not describe planned network isolation, baseline comparisons,
    attack simulations or load-test results as completed until evidence
    has been collected.

## 13. Stop the Infrastructure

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

## 14. Git Versioning and Milestones

The project uses Git for source control and milestone tracking.

### Phase 3 stable checkpoint

  Item     Value
  -------- -----------------------------
  Commit   `94f1b6a`
  Tag      `phase-3-done`
  Status   Previously pushed to GitHub

### Phase 4 implementation checkpoint

  ---------------------------------------------------------------------------------
  Item                        Value
  --------------------------- -----------------------------------------------------
  Commit                      `34b754d`

  Commit message              `add policy service with rules table and audit log`

  Tag                         `phase-4-done`

  Local implementation        Committed

  Tag status                  Pushed to GitHub

  Main branch synchronization Local and remote `main` had diverged; README merge
                              was being resolved when this document was prepared
  ---------------------------------------------------------------------------------

The Phase 4 tag identifies the implementation commit. Do not assume the
Phase 4 commit has been pushed to remote `main` until a successful
`git push` is confirmed.

### Repository

https://github.com/Prash-Mayank/Zero-Trust-Network-Security-Implementation

------------------------------------------------------------------------

**Project principle: Never Trust, Always Verify.**
