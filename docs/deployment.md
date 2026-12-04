# Deploying the public demo

This guide publishes ChatSphere to [Render](https://render.com) from the `render.yaml` Blueprint at
the repository root. It provisions four resources:

| Resource | Kind | Plan | Purpose |
| --- | --- | --- | --- |
| `chatsphere-api` | Web service (Docker, `backend/`) | free | Spring Boot API, Flyway migrations on boot |
| `chatsphere-demo` | Web service (Docker, `frontend/`) | free | Nginx serving the React build and proxying `/api` + `/ws` |
| `chatsphere-db` | Render Postgres 16 | free | Primary database |
| `chatsphere-cache` | Render Key Value (Redis) | free | Presence and typing state |

The browser only ever talks to `chatsphere-demo`, so the session cookie and the WebSocket are
first-party. `chatsphere-demo` reaches the API over Render's private network using the
`hostport` reference, and the API reaches Postgres and Key Value the same way.

## Why Render

- Runs the existing Dockerfiles unchanged; no rewrite to a function runtime.
- Managed Postgres and Redis-compatible Key Value on the same private network.
- Free tier for all four resources, so a portfolio demo costs nothing to try.
- Blueprint file means the whole topology is one "Apply" click and stays reproducible.

Kafka is deliberately **not** provisioned. The demo sets `KAFKA_LISTENER_AUTO_STARTUP=false` and
`OUTBOX_DISPATCH_ENABLED=false`, so no consumer container retries a missing broker and the outbox
dispatcher stays idle. Direct messaging, groups, attachments, reactions, replies, search, blocks,
reports, presence and realtime delivery all work without it; the asynchronous notification
fan-out path is the only part left unexercised.

## Publish it (exact clicks)

1. Push this repository to GitHub with `render.yaml` at the root (branch `main`).
2. Open <https://dashboard.render.com> and sign in with GitHub.
3. Click **New +** (top right) → **Blueprint**.
4. Choose the `ChatSphere` repository → **Connect**.
5. Leave **Branch** on `main`. Render reads `render.yaml` and lists the four resources.
6. Confirm each service shows the **Free** instance type, then click **Apply**.
7. Wait for `chatsphere-api` to finish its first build (Maven inside Docker, ~4–8 minutes on the
   free build instance) and turn **Live**, then for `chatsphere-demo` to go **Live**.
8. Open the frontend URL shown on the `chatsphere-demo` page —
   `https://chatsphere-demo.onrender.com` — and register two accounts in two browser profiles to
   try realtime messaging.

No environment variables need to be typed: database credentials, the Redis host/port, the
private-network backend address and the CORS origin are all wired by the Blueprint.

### Verify the deployment

- `https://<frontend-host>/api/v1/health` returns `{"status":"UP",...}`.
- The landing page loads and the roadmap renders.
- Register, sign in, open a direct chat, send a message, react, reply, upload a file.
- Open the same conversation in a second browser profile: the message appears without a reload.

## Free-tier limits to know before sharing the link

- **Cold starts.** A free web service sleeps after 15 idle minutes and takes about a minute to
  wake. The first visit after inactivity shows a loading page.
- **Free Postgres expires 30 days after creation** (14-day grace period). Upgrade the database to
  a paid plan, or re-create it, before a long-lived demo link is needed.
- **Uploads are ephemeral.** Attachment bytes live on the container filesystem, so they disappear
  on redeploy or after a spin-down. The message rows remain. A production build would move
  attachments to object storage.
- **Sessions are in-memory.** A restart or spin-down signs everyone out.
- **512 MB RAM per service.** `JAVA_TOOL_OPTIONS` caps the heap at 70% and selects Serial GC;
  keep that if you change plans.

## Costs if you want it always on

Free is enough for a portfolio link you show once. Always-on is roughly $20/month: two Starter
web services ($7 each) and a Basic Postgres ($6). Bump `plan:` in `render.yaml` (or in the
dashboard) and re-sync the Blueprint.

## Locally verified container behaviour

The images behind this Blueprint were built and run on a laptop before writing the config, with
`SPRING_PROFILES_ACTIVE=prod`, a real Postgres, Redis, Kafka disabled and `PORT=10000`:

- `/actuator/health` returns `UP` and Flyway applies `V1`–`V9`.
- No Kafka connection attempts appear in the log once the listener flag is off.
- Sign-in, conversation list, send, attachment upload/download and soft delete work through the
  Nginx proxy; anonymous downloads return `401`.
- The STOMP handshake through `/ws` returns `101` for the configured origin and `403` for any
  other origin.
- `/app/attachments` is writable by the non-root `app` user.

## Local parity check

The same images run locally:

```bash
docker build -t chatsphere-api:demo backend
docker build -t chatsphere-web:demo frontend
```

`backend/Dockerfile` creates `/app/attachments` owned by the runtime user, and the Nginx template
consumes `BACKEND_HOSTPORT` (`host:port`, no scheme), which `docker-compose.yml` already sets to
`backend:8080` for the `full` profile.
