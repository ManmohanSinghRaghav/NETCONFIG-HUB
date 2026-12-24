# NetConfig Hub

NetConfig Hub is a Java 21 / Spring Boot backend for registering network devices and managing configuration documents with immutable version history, JSON comparison, and rollback. Configurations are stored as documents; the application does not connect to network equipment.

## Current implementation

- Device CRUD with hostname search, type/status filters, paging, IP validation, and duplicate detection.
- JSON, YAML, and text configuration documents associated with devices.
- Configuration updates and explicit version creation append immutable history records.
- JSON diffs report added, removed, modified, and unchanged paths; array positions and nested objects are supported.
- Rollback copies an earlier version into a new version and never decreases the version number.
- JWT authentication, BCrypt password hashing, ADMIN/OPERATOR/VIEWER authorization, and admin-only user role management.
- Append-only application audit events for device/configuration changes, version creation, rollback, registration, and authentication.
- PostgreSQL persistence, Flyway migrations, optimistic locking, request validation, and centralized API errors.
- Docker Compose, a multi-stage non-root image, GitLab CI, and a Jenkins pipeline.
- A configurable Helm chart with probes, resource constraints, ConfigMap/Secret support, and optional Ingress.

PostgreSQL Testcontainers integration tests are included. The Helm chart has not been deployed to a live Kubernetes cluster.

## Authentication and roles

Public registration creates `VIEWER` accounts only; users cannot select their own role. Bootstrap the first administrator with environment variables before starting Compose:

```bash
export INITIAL_ADMIN_USERNAME=admin
export INITIAL_ADMIN_EMAIL=admin@example.com
export INITIAL_ADMIN_PASSWORD='replace-with-a-unique-password-of-12-or-more-characters'
export JWT_SECRET='replace-with-a-random-secret-of-at-least-32-bytes'
docker compose up --build
```

The chart supports either an existing Kubernetes Secret or a Secret rendered from supplied values. Do not commit deployment credentials or pass production secrets in command-line arguments; use protected CI/CD variables or a secret manager. The Compose defaults are local-development-only.

| Role | Permissions |
| --- | --- |
| ADMIN | Manage devices, configurations, users, roles, and audit log access |
| OPERATOR | View devices; create/update configurations, create versions, compare, and rollback |
| VIEWER | Read devices/configurations/version history and compare |

The JWT subject identifies the account; authorization uses the account's current database role, so a role change takes effect for already-issued tokens.

Register and obtain a JWT:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"viewer1","email":"viewer1@example.com","password":"replace-this-with-a-long-password"}'
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"usernameOrEmail":"viewer1","password":"replace-this-with-a-long-password"}'
```

For authenticated API calls, set `ACCESS_TOKEN` to the returned JWT and provide it in the `Authorization: Bearer` header. Tokens expire after `JWT_EXPIRATION_SECONDS` (default 3600). Never log or commit the token or JWT secret.

## Architecture

```text
REST controllers -> services (transactions and domain rules) -> Spring Data JPA -> PostgreSQL
                                        |
                                        +-> configuration version history and diff engine
```

`devices` are referenced by `configurations`; each configuration owns version records keyed by configuration and monotonically increasing version number. PostgreSQL foreign keys and unique constraints enforce these relationships. Configuration updates use a JPA version column to detect concurrent writes.

## Run locally

Requirements: Java 21, Maven 3.9+, and Docker Compose.

```bash
docker compose up --build
```

Set the required `JWT_SECRET` and bootstrap administrator variables as shown above before running Compose. The database password default is local-only; override `POSTGRES_PASSWORD` before using a shared environment. The application listens on `http://localhost:8080`; health is available at `/actuator/health`. Stop with `docker compose down`; add `-v` to remove the local database volume. Inspect logs with `docker compose logs -f app`.
OpenAPI JSON and Swagger UI are available at `/v3/api-docs` and `/swagger-ui/index.html`.

To run directly with Maven, start PostgreSQL and provide connection settings:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:5432/netconfig
export DATABASE_USERNAME=netconfig
export DATABASE_PASSWORD='your-local-password'
export JWT_SECRET='at-least-32-random-bytes-from-a-secret-manager'
mvn spring-boot:run
```

Flyway creates the schema on startup. Hibernate validates rather than mutates the schema.

## API overview

Device endpoints:

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/v1/devices` | Register a device |
| GET | `/api/v1/devices` | Search/filter devices; accepts `hostname`, `type`, `status`, `page`, `size`, and `sort` |
| GET | `/api/v1/devices/{id}` | Retrieve a device |
| PUT | `/api/v1/devices/{id}` | Replace device attributes |
| DELETE | `/api/v1/devices/{id}` | Delete a device (409 if configurations still reference it) |

Configuration endpoints:

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/v1/devices/{deviceId}/configurations` | Create configuration and version 1 |
| GET | `/api/v1/devices/{deviceId}/configurations` | List a device's configurations |
| GET / PUT / DELETE | `/api/v1/configurations/{id}` | Read, revise (creates a version), or delete |
| GET | `/api/v1/configurations/{id}/versions` | List immutable versions |
| GET | `/api/v1/configurations/{id}/versions/{versionNumber}` | Read a version |
| POST | `/api/v1/configurations/{id}/versions` | Append a version |
| GET | `/api/v1/configurations/{id}/diff?fromVersion=1&toVersion=2` | Compare JSON versions |
| POST | `/api/v1/configurations/{id}/rollback/{versionNumber}` | Restore content as a new version |
| POST | `/api/v1/auth/register` | Register a VIEWER account |
| POST | `/api/v1/auth/login` | Authenticate and receive a JWT |
| GET | `/api/v1/auth/me` | Return the authenticated account |
| GET | `/api/v1/users` | Admin-only paginated user list |
| PUT | `/api/v1/users/{id}/role` | Admin-only role update |
| GET | `/api/v1/audit-logs` | Admin-only paginated/filterable audit history |
| GET | `/api/v1/audit-logs/{id}` | Admin-only audit record |

Example:

```bash
curl -X POST http://localhost:8080/api/v1/devices \
  -H 'Content-Type: application/json' \
  -d '{"deviceName":"edge-01","hostname":"edge-01.example.net","ipAddress":"192.0.2.10","deviceType":"ROUTER","status":"ACTIVE"}'
```

```bash
curl -X POST http://localhost:8080/api/v1/devices/1/configurations \
  -H 'Content-Type: application/json' \
  -d '{"configurationName":"running","description":"Edge config","configurationContent":"{\"hostname\":\"edge-01\",\"enabled\":true}","configurationFormat":"JSON","changeDescription":"Initial version"}'
```

The diff is a JSON array of `{path, changeType, fromValue, toValue}` objects, using JSON Pointer paths. The service reports `UNCHANGED` leaves as well as changes. Non-JSON formats can be stored and validated for YAML syntax, but are not diffable yet. Audit endpoints support `userId`, `action`, `from`, and `to` query filters.

## Build and tests

```bash
mvn test
mvn verify
```

Unit tests cover device IP/duplicate validation, registration password hashing, nested and array JSON diffs, null/added/removed values, and rollback version monotonicity. A Testcontainers integration test exercises PostgreSQL migrations, authentication/RBAC, configuration history, diff, rollback, and audit reads. `mvn verify` writes JaCoCo output to `target/site/jacoco/`; current line coverage is 78.3%, below the aspirational 85% project goal.

## Delivery

The GitLab pipeline validates, compiles, tests, generates JaCoCo output, packages the JAR, and builds/publishes a container image. Registry publishing uses GitLab's protected `CI_REGISTRY_USER` / `CI_REGISTRY_PASSWORD` variables. The `Jenkinsfile` runs Maven verification and supports registry credentials managed by Jenkins; configure `Java 21`, `Maven 3`, `IMAGE_NAME`, and `REGISTRY_URL` in Jenkins.

## Kubernetes / Helm

The chart expects an external PostgreSQL service and defaults to an existing Secret named `netconfig-hub-credentials`. Create that Secret in the namespace (or set `secret.existingSecret`), then deploy:

```bash
helm lint helm/netconfig-hub
kubectl create secret generic netconfig-hub-credentials \
  --from-literal=DATABASE_USERNAME="$DATABASE_USERNAME" \
  --from-literal=DATABASE_PASSWORD="$DATABASE_PASSWORD" \
  --from-literal=JWT_SECRET="$JWT_SECRET" \
  --from-literal=INITIAL_ADMIN_USERNAME="$INITIAL_ADMIN_USERNAME" \
  --from-literal=INITIAL_ADMIN_EMAIL="$INITIAL_ADMIN_EMAIL" \
  --from-literal=INITIAL_ADMIN_PASSWORD="$INITIAL_ADMIN_PASSWORD"
helm upgrade --install netconfig-hub helm/netconfig-hub \
  --set image.repository=registry.example.com/netconfig-hub \
  --set image.tag=0.1.0 \
  --set database.url=jdbc:postgresql://postgres.example:5432/netconfig
```

For production, use `secret.existingSecret` with the keys listed in `helm/netconfig-hub/templates/secret.yaml`, configure ingress TLS, and provide durable PostgreSQL storage outside this application chart.
