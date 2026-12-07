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

  Phase 5                 Containerized           Completed and verified
                          deployment and network  
                          isolation               

  Phase 6                 Baseline login-only     Planned
                          implementation          

  Phase 7                 Security attack         Planned; script
                          simulations against     prepared, full
                          baseline and Zero Trust comparative execution
                          implementations         pending

  Phase 8                 Load testing and        Planned
                          performance evaluation  
  -----------------------------------------------------------------------

Phases 6--8 remain future work. Their results must be recorded only
after implementation and testing. The Phase 5 attack-script changes do
not mean that the complete Phase 7 attack campaign has been executed.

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
├── body.json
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
├── attacks/                    # Attack simulation script
├── loadtests/                  # Phase 8 load tests (planned)
├── docs/                       # Diagrams, logs and phase documentation
└── research/                   # Project research material
```

The Phase 5 network-isolation notes are in
`docs/phase5-network-isolation.md`. The attack runner is
`attacks/run-attacks.ps1`. The full Phase 7 comparative attack campaign
remains pending.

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
checks. The complete Phase 7 comparative attack campaign has not yet
been recorded as executed.

Detailed Phase 5 notes are available in
`docs/phase5-network-isolation.md`.

## 12. Automated Test Results

The following Maven test suites were executed successfully during Phase
4:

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

These counts represent the recorded Phase 4 test runs. The Phase 5
Docker image build used `-DskipTests`; the Phase 5 results above are
deployment and live connectivity checks, not a new 46-test execution.

Run the suites again after making code changes.

## 13. Development and Security Notes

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
-   Do not describe the baseline comparison, full attack campaign or
    load-test results as completed until their implementation and
    evidence have been collected.

## 14. Stop the Infrastructure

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

## 15. Git Versioning and Milestones

The project uses Git for source control and milestone tracking.

  -----------------------------------------------------------------------
  Milestone         Commit            Tag               GitHub status
  ----------------- ----------------- ----------------- -----------------
  Phase 3 --- API   `94f1b6a`         `phase-3-done`    Pushed
  Gateway                                               

  Phase 4 ---       `34b754d`         `phase-4-done`    Tag pushed;
  Policy Service                                        implementation
  implementation                                        included in
                                                        merged `main`

  Phase 4 README    `b6234d2`         ---               Pushed
  integration merge                                     

  Phase 5 ---       `9d36326`         `phase-5-done`    Pushed
  Containerized                                         
  deployment and                                        
  network isolation                                     
  -----------------------------------------------------------------------

The latest verified `main` commit is:

``` text
9d36326 add containerized deployment with network isolation
```

The final Git verification reported:

-   Local `main` matched `origin/main`.
-   Working tree was clean.
-   `phase-3-done`, `phase-4-done` and `phase-5-done` were created and
    pushed to GitHub.

### Repository

https://github.com/Prash-Mayank/Zero-Trust-Network-Security-Implementation

------------------------------------------------------------------------

**Project principle: Never Trust, Always Verify.**
