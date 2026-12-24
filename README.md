# NetConfig Hub

NetConfig Hub is a Java 21 / Spring Boot backend for registering network devices and managing configuration documents with immutable version history, JSON comparison, and rollback. Configurations are stored as documents; the application does not connect to network equipment.

## Current implementation

- Device CRUD with hostname search, type/status filters, paging, IP validation, and duplicate detection.
- JSON, YAML, and text configuration documents associated with devices.
- Configuration updates and explicit version creation append immutable history records.
- JSON diffs report added, removed, modified, and unchanged paths; array positions and nested objects are supported.
- Rollback copies an earlier version into a new version and never decreases the version number.
- PostgreSQL persistence, Flyway migrations, optimistic locking, request validation, and centralized API errors.
- Docker Compose, a multi-stage non-root image, GitLab CI, and a Jenkins pipeline.

Authentication/RBAC, audit logs, Kubernetes/Helm, and API UI documentation are planned follow-up phases and are not implemented yet. Until authorization is added, do not expose this service to untrusted networks.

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

The Compose file's default database password is for local development only. Override `POSTGRES_PASSWORD` before using a shared environment. The application listens on `http://localhost:8080`; health is available at `/actuator/health`. Stop with `docker compose down`; add `-v` to remove the local database volume. Inspect logs with `docker compose logs -f app`.

To run directly with Maven, start PostgreSQL and provide connection settings:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:5432/netconfig
export DATABASE_USERNAME=netconfig
export DATABASE_PASSWORD='your-local-password'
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

The diff is a JSON array of `{path, changeType, fromValue, toValue}` objects, using JSON Pointer paths. The service reports `UNCHANGED` leaves as well as changes. Non-JSON formats can be stored and validated for YAML syntax, but are not diffable yet.

## Build and tests

```bash
mvn test
mvn verify
```

Unit tests cover device IP/duplicate validation, nested and array JSON diffs, null/added/removed values, and rollback version monotonicity. `mvn verify` writes JaCoCo output to `target/site/jacoco/`. No coverage threshold is claimed. PostgreSQL integration tests using Testcontainers have not yet been added.

## Delivery

The GitLab pipeline validates, compiles, tests, generates JaCoCo output, packages the JAR, and builds/publishes a container image. Registry publishing uses GitLab's protected `CI_REGISTRY_USER` / `CI_REGISTRY_PASSWORD` variables. The `Jenkinsfile` runs Maven verification and supports registry credentials managed by Jenkins; configure `Java 21`, `Maven 3`, `IMAGE_NAME`, and `REGISTRY_URL` in Jenkins.
