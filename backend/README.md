# ChatSphere API (backend)

Spring Boot 3.5.16 / Java 17 modular monolith. Phase 1: health endpoint, RFC 7807 error
contract, security baseline and JPA entities validated against the frozen Flyway schema.

## Build and test

```powershell
.\mvnw.cmd -B clean test          # no database or Docker required
.\mvnw.cmd -B -DskipTests package
.\mvnw.cmd -B verify              # additionally runs ChatSphereApplicationIT via Testcontainers
```

`*IT` tests are handled by maven-failsafe-plugin, so they are excluded from `mvn test`.
`ChatSphereApplicationIT` is skipped automatically when Docker is unavailable
(`@Testcontainers(disabledWithoutDocker = true)`).

## Local run

Start PostgreSQL from the repository compose stack, then:

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway applies `db/migration/V1__init_core_schema.sql` on boot; Hibernate runs with
`ddl-auto=validate`, so any drift between entities and the DDL fails startup. Seed data in
`db/seed/` is developer-only and is never applied automatically.

## Configuration

- `spring.application.name`, `app.version` feed the health payload.
- `SERVER_PORT` (default 8080), `SPRING_DATASOURCE_URL`, `POSTGRES_USER`, `POSTGRES_PASSWORD`.
  When `SPRING_DATASOURCE_URL` is unset, the local JDBC URL is derived from `POSTGRES_PORT`
  (default 5432), so the backend follows a Compose host-port change automatically.
- `APP_CORS_ALLOWED_ORIGINS` — comma-separated; defaults to the two local Vite origins.
- Actuator exposes only `health,info`; health details are never shown.

The `dev` datasource credentials in `application.yml` are intentionally local-only fallbacks.
The `prod` profile requires all datasource variables with no defaults.

## Phases

Phases 1–3 implement health, session authentication, profiles/search, direct conversations and
persisted message history with cursor pagination. `group`, `websocket`, `presence`,
`notification` and `event` remain documented empty packages: no Kafka/Redis/WebSocket starters
are on the classpath yet.
