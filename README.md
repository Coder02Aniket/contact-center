# Contact Center Routing Platform

Routes customer chats to agents by skill, priority and wait time, streams messages in
real time, and gives supervisors a live view of queues and agent states.

Built as a portfolio project: one deployable Spring Boot app split into modules, PostgreSQL
with Flyway migrations, Redis for atomic assignment, STOMP over WebSocket, a React frontend,
Testcontainers integration tests, GitHub Actions CI and k6 load tests.

## Stack

Java 21 · Spring Boot 3.5 · Spring Security (JWT) · Spring Data JPA · Spring WebSocket (STOMP)
· PostgreSQL 16 + Flyway · Redis 7 · React + Vite · Docker Compose · JUnit 5, Mockito,
Testcontainers, AssertJ · GitHub Actions · k6

## Run locally

Prerequisites: Java 21, Docker, Maven wrapper (committed).

```bash
cp .env.example .env          # optional: only if you want non-default local values
docker compose up -d          # PostgreSQL 5432, Redis 6379
./mvnw spring-boot:run
```

The app listens on `http://localhost:8080`. PostgreSQL and Redis are the only external
services; the app ships with local defaults for both and reads every setting from
environment variables (see `.env.example`).

## Test

```bash
./mvnw verify
```

Integration tests start PostgreSQL and Redis through Testcontainers, so Docker must be
running. No local database is required, and no test touches the compose services.

## Project layout

```
src/main/java/com/anike/contactcenter/
  auth/       accounts, JWT issuance, refresh tokens
  routing/    agents, skills, queues, routing strategies, chat assignment
  chat/       messages and conversation persistence
  presence/   online state, heartbeats, supervisor feed
  common/     error handling, security and web helpers
src/main/resources/db/migration/   Flyway migrations (the only source of schema truth)
frontend/                          React + Vite app (Phase 4)
docs/                              performance results and design notes
```

Package boundaries are enforced by convention: modules call each other through service
interfaces, never through another module's repositories.

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/contact_center` | JDBC URL |
| `DB_USER` / `DB_PASSWORD` | `contact_center` | Database credentials |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis connection |
| `SERVER_PORT` | `8080` | HTTP port |
| `JWT_SECRET` | local dev value | HS256 signing key, minimum 32 bytes |
| `COOKIE_SECURE` | `false` | Mark the refresh cookie `Secure` (set `true` behind HTTPS) |
| `APP_BOOTSTRAP_SUPERVISOR_EMAIL` / `_PASSWORD` | unset | Creates the first supervisor on startup when both are set |

The default `JWT_SECRET` is a local development value. Production deployments must set
their own secret and must not set the bootstrap supervisor variables.

## Status

Phase 1 (foundation) is in progress. The full plan, module ownership and decision log live
in [PLAN.md](PLAN.md).
