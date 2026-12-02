# ChatSphere — Runbook

Short operational notes for local/prod-like Docker workflows.

## Start / stop

```powershell
docker compose up -d                    # infrastructure only: postgres, redis, kafka
docker compose --profile full up --build  # build + start backend and frontend too
docker compose ps                       # show state and health
docker compose down                     # stop and remove containers (keeps named volumes)
docker compose down -v                  # DESTROYS all database/redis/kafka data
```

The `backend` and `frontend` services are in the `full` profile. Without `--profile full`
they are not created, so backend/frontend run on the host (`mvnw spring-boot:run`, `npm run dev`).

## Verify health

```powershell
docker compose ps
docker compose exec postgres pg_isready -U chatsphere -d chatsphere
docker compose exec redis redis-cli -a $env:REDIS_PASSWORD ping
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

All three services should show `healthy` in `docker compose ps` before the `full` stack starts
(the backend `depends_on` waits for them).

## Logs

```powershell
docker compose logs -f postgres redis kafka
docker compose --profile full logs -f backend frontend
```

## Migrations

Flyway runs automatically when the backend boots (`ddl-auto=validate`, so the JPA entities must
match `V1__init_core_schema.sql` exactly). To inspect applied migrations:

```powershell
docker compose exec postgres psql -U chatsphere -d chatsphere -c \
  "select version, description, success from flyway_schema_history order by installed_rank;"
```

Do not edit an already-applied migration; add `V2__...` instead. Demo seed SQL is **not** a
migration — see `backend/src/main/resources/db/seed/README.md`.

## Reset the database safely

**WARNING: this deletes every user, conversation and message in the local volume.**

```powershell
docker compose stop backend      # if running
docker compose stop postgres
docker compose rm -f postgres
docker volume rm chatsphere_postgres-data
docker compose up -d postgres
```

The exact volume name is `<project>_postgres-data` (`chatsphere_postgres-data` for this repo;
check with `docker volume ls`). Never use `docker compose down -v` unless you intend to lose
all three data volumes.

## Port conflicts

Ports come from `.env`: `POSTGRES_PORT` (5432), `REDIS_PORT` (6379), `KAFKA_PORT` (9092),
`BACKEND_PORT` (8080), `FRONTEND_PORT` (3000). If a port is taken:

```powershell
# Windows: find the process holding a port
netstat -ano | findstr :5432
```

Set a different host port in `.env` and `docker compose up -d` again. Container-internal ports
stay fixed; only the host side changes. The backend derives its local JDBC URL from
`POSTGRES_PORT`, so changing that variable is enough for `mvnw spring-boot:run` (unless you have
set `SPRING_DATASOURCE_URL` explicitly, which wins). A common case on developer machines is a
native PostgreSQL already listening on `5432`; set `POSTGRES_PORT=5433` to keep both.

Note that changing `KAFKA_PORT` does not require changing `KAFKA_ADVERTISED_LISTENERS` (it stays
`kafka:9092` on the compose network).

## Troubleshooting

| Symptom | Check |
|---|---|
| `postgres` unhealthy | `docker compose logs postgres`; confirm `POSTGRES_PASSWORD` is set in `.env` |
| `redis` unhealthy | `docker compose logs redis`; password in healthcheck comes from container `REDIS_PASSWORD` |
| `kafka` unhealthy | `docker compose logs kafka`; allow ~30 s start period; verify `KAFKA_CLUSTER_ID` is unchanged |
| Backend `validate` error | JPA mapping drift vs `docs/database-schema.md` — fix the entity, not the frozen V1 |
| `nginx` 502 for `/api` | backend must be in the `full` profile and `BACKEND_URL=http://backend:8080` |
