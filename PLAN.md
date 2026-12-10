# Contact Center Routing Platform — Build Plan

A Spring Boot application that routes customer chats to agents by skill, priority and
wait time, with real-time messaging and a supervisor dashboard. Portfolio project
demonstrating backend design, full-stack work, testing discipline, CI and performance
measurement.

This document is the working plan and the decision log. It is updated when a decision
changes. It is not a substitute for the code: where the two disagree, the code wins and
this file gets corrected.

---

## 1. Fixed stack

| Area | Choice |
|---|---|
| Language / runtime | Java 21 |
| Framework | Spring Boot 3.x, Maven (wrapper committed) |
| Web | Spring Web, Spring Security (JWT via OAuth2 resource server), Spring WebSocket (STOMP) |
| Persistence | PostgreSQL 16 + Flyway, Spring Data JPA |
| Cache / coordination | Redis 7 |
| Frontend | React + Vite, in `frontend/` |
| Local infra | Docker Compose |
| Testing | JUnit 5, Mockito, Testcontainers (Postgres, Redis), AssertJ |
| CI | GitHub Actions |
| Load testing | k6 |

No substitutions without recording the reason here.

## 2. Architecture rules

- **One deployable app**, packages split by module: `auth`, `routing`, `chat`, `presence`,
  `common`.
- **Modules talk through interfaces and services**, never through another module's
  repositories. A controller in `routing` that needs an account calls `auth`'s service
  interface; it never injects `auth`'s repository.
- **Routing logic sits behind `RoutingStrategy`** so strategies are swappable and unit
  testable without Spring.
- **Controllers stay thin**: validate, call a service, map to a DTO. No entities in API
  responses.
- **Schema changes via Flyway only.** `spring.jpa.hibernate.ddl-auto=validate`, never
  `update`.

### Module ownership

| Module | Owns | Exposes |
|---|---|---|
| `auth` | `users`, `refresh_tokens` | `AccountProvisioningService`, `PrincipalService` |
| `routing` | `agents`, `skills`, `agent_skills`, `queues`, `chat_sessions` | `AgentDirectory`, `AssignmentService`, `AgentLifecycle` |
| `chat` | `messages` | `MessageStore`, `ChatParticipantPolicy` |
| `presence` | no tables of its own; drives `agents.status` through routing's interface | `PresenceService` (STOMP-facing) |
| `common` | error handling, pagination, security helpers, shared enums | `ApiError`, exceptions, `GlobalExceptionHandler` |

`auth` owns identity only. Agent profile, skills, capacity and status are routing/presence
concerns, which is why `agents` is created in `routing` even though the task list introduces
it together with `users`.

## 3. Coding conventions

- Constructor injection only. No field `@Autowired`.
- Records for DTOs. Bean Validation on every request body.
- All error JSON from a single `@RestControllerAdvice`.
- No commented-out code, no unused imports, no TODOs left behind.
- Every behavior ships with tests in the same change.
- No new dependency without a stated reason.

### Commit and workflow rules

- Before coding a phase, list files to create/change and get approval when non-trivial.
- After each task: `./mvnw verify`, fix failures, summarize.
- Never weaken or delete a test to make the build pass — report instead.
- One commit per task: `feat(routing): ...`, `test(chat): ...`, `chore: ...`.

---

## 4. Decisions

| # | Decision | Rationale | Date |
|---|---|---|---|
| D1 | Project at `Projects/contact-center`, groupId `com.anike`, base package `com.anike.contactcenter` | Sibling project `job-applier` already exists in `Projects/`; a dedicated folder keeps repos independent | Phase 1 |
| D2 | JWT via `spring-boot-starter-oauth2-resource-server` (Nimbus), HS256, secret from env | No third-party JWT library needed for issue + verify; standard filter chain; swapping HS256→RSA later is configuration | Phase 1 |
| D3 | Access token 15 min in JSON; refresh token 7 days in `httpOnly` + `SameSite=Strict` cookie, rotated on use, only SHA-256 hashes persisted | Phase 4 stores the access token in memory, so a page reload needs a refresh path that JS cannot read | Phase 1 |
| D4 | Refresh reuse revokes the whole token chain | Turns a stolen refresh token into a detectable, contained event | Phase 1 |
| D5 | `POST /api/auth/register` always creates `CUSTOMER`; agent/supervisor accounts are provisioned by a supervisor | Removes the privilege-escalation path entirely | Phase 1 |
| D6 | First supervisor created by a startup runner from `APP_BOOTSTRAP_SUPERVISOR_EMAIL` / `_PASSWORD`, only when both set | Migrations cannot read env vars; a hardcoded hash in a migration would be a committed credential | Phase 1 |
| D7 | `ddl-auto=validate` plus entities mapped for every table in Phase 1 | Catches migration/entity drift immediately instead of at first query | Phase 1 |
| D8 | UUID primary keys | IDs are exposed in URLs and WebSocket destinations; UUIDs avoid enumeration and leak no volume | Phase 1 |
| D9 | Redis wired in Phase 1 (compose + starter + container asserted in test base) | Phase 2's atomic assignment depends on it; proving connectivity early avoids a mid-phase detour | Phase 1 |
| D10 | CSRF for the refresh cookie handled by `SameSite=Strict` + rotation, documented as a tradeoff | Only one cookie-authenticated state-changing route; full double-submit CSRF is disproportionate here | Phase 1 |
| D11 | `users.display_name` added (NOT NULL, derived from the email local part when not supplied) | Without it the customer widget has no label for an agent except the agent's email address. Treats the plan's `users` column list as a minimum, not a maximum | Phase 1 |
| D12 | Agent capacity is `agents.active_chats` + a conditional single-row `UPDATE ... WHERE active_chats < capacity`, not a COUNT of chats under an agent row lock | `SKIP LOCKED` prevents double assignment but says nothing about capacity. A counter makes the capacity check atomic and deadlock-free by construction; a COUNT would require holding an agent lock while reading another table, so lock ordering would have to be argued in review | Phase 2 |
| D13 | The claim loop skips chats no eligible agent can take (bounded at 500 per call) instead of stopping at the head of the queue | One chat requiring a skill nobody staffs would otherwise block every chat behind it. Priority order is preserved over the set of assignable chats | Phase 2 |
| D14 | `POST /api/chats/{id}/accept` and `GET /api/chats/{id}` added | The timeout/requeue rule is untestable without an accept path, and the customer widget needs to poll its own chat until Phase 3 adds STOMP. Neither adds a new state or table | Phase 2 |
| D15 | `messages` is owned by `chat`; routing exposes a `ChatDirectory` snapshot of participants and status | Lets the transcript live in its own module without creating a second source of truth for who may enter a room. The participant rule is one call into routing, which still owns the chat row | Phase 3 |
| D16 | STOMP identity comes from the same JWT at CONNECT; authorization runs in a `ChannelInterceptor` on SUBSCRIBE and SEND | A check in the UI is not a boundary. A denied frame is dropped and a `StompError` is delivered on `/user/queue/errors`, so one bad subscription cannot tear down a healthy session | Phase 3 |
| D17 | Presence records live sessions as a Redis set `presence:user:{id}` with a refreshed TTL; `agents.status` remains routing's source of truth | Postgres answers "may this agent take work", Redis answers "is another tab still open"; neither can answer both. A crashed process loses its set to the TTL instead of pinning an agent online forever | Phase 3 |
| D18 | Reconnect only flips `OFFLINE` to `AVAILABLE`; an explicit `BUSY` survives a second tab | Otherwise opening a second tab would silently put an agent back into rotation | Phase 3 |
| D19 | An agent disconnect requeues every `ASSIGNED` and `ACTIVE` chat, releasing one capacity slot per chat; startup reconciliation marks all agents `OFFLINE` and requeues everything in progress | PLAN §7 says disconnect requeues active chats, and a chat accepted mid-conversation is the one that most needs a new agent. Startup applies the same rule to a crash, which is sound only because deployment is single-instance | Phase 3 |
| D20 | The supervisor overview is one record served by `GET /api/supervisor/overview` and pushed every 2 s (configurable) to `/topic/supervisor/overview` | One shape for first paint and live updates, so the dashboard parses a single document. A periodic rebuild shows growing wait times without a timer per chat | Phase 3 |

### Open questions

| # | Question | Blocks | Status |
|---|---|---|---|
| Q1 | Is `POST /api/agents` (supervisor provisioning, used for the 403 test) in scope for Phase 1? | Phase 1 commit 3 | Accepted into Phase 1 |
| Q2 | Node/npm not on PATH - needed for Phase 4 | Phase 4 | Resolved: Bun 1.4.4 is on PATH. Use `bun install` and run Vite under Bun (`bunx --bun vite`) so no Node install is required |
| Q3 | The design requires the accept countdown to come from the API, but `ChatResponse` currently exposes `assignedAt` only. Add an absolute `acceptDeadline` (or `assignmentTimeoutSeconds`) in Phase 3 alongside the STOMP assignment push | Phase 4 | Resolved in Phase 4: `ChatResponse`, `ChatAssignedEvent` and `AssignmentNotification` carry an absolute `acceptDeadline` computed by `AssignmentWindow` from `CHAT_ASSIGNMENT_TIMEOUT`, so the console no longer derives the deadline |
| Q4 | Customers need a skill catalog to choose from, and skills currently exist only when an agent is provisioned with one. Add `GET /api/skills` when the widget is built | Phase 4 | Resolved in Phase 4: `GET /api/skills` lists existing names to any signed-in user, the widget offers them as an optional topic, and General is the default. There is no customer-side skill creation, so a chat can never ask for a queue that does not exist |

---

## 5. Phase 1 — Foundation

### Prerequisites

- Docker Desktop running (Testcontainers and `docker compose up` both need the daemon).
- Java 21 and Maven on PATH (verified: Java 21.0.3, Maven 3.9.9).

### Commit 1 — `chore: scaffold Spring Boot project and local infra`

```
pom.xml                                   Boot 3.x parent, Java 21
mvnw, mvnw.cmd, .mvn/wrapper/*            generated via mvn wrapper:wrapper
.gitignore, .editorconfig, .env.example
docker-compose.yml                        postgres:16 + redis:7, named volumes, healthchecks
src/main/resources/application.yml        env-var driven with local defaults
src/main/resources/application-test.yml
src/main/java/com/anike/contactcenter/ContactCenterApplication.java
README.md                                 what it is, how to run
```

Config: `SPRING_DATASOURCE_URL` defaulting to `jdbc:postgresql://localhost:5432/contact_center`,
`ddl-auto=validate`, `open-in-view=false`.

Dependencies added: `web`, `data-jpa`, `validation`, `security`,
`oauth2-resource-server`, `flyway-core`, `flyway-database-postgresql`, `postgresql`,
`data-redis`, `starter-test`, `spring-boot-testcontainers`,
`testcontainers:junit-jupiter`, `testcontainers:postgresql`. No Lombok: records for DTOs,
plain entities.

### Commit 2 — `feat(schema): Flyway baseline for identity and routing tables`

```
src/main/resources/db/migration/V1__identity_and_routing.sql
  users(id uuid pk, email unique, password_hash, role + check, created_at)
  agents(id uuid pk, user_id fk unique, status + check, created_at)
  skills(id uuid pk, name unique)
  agent_skills(agent_id, skill_id, pk both)
  queues(id uuid pk, name unique, created_at)
auth/domain/User.java, Role.java
auth/repository/UserRepository.java
routing/domain/Agent.java, AgentStatus.java, Skill.java, Queue.java
routing/repository/AgentRepository.java, SkillRepository.java, QueueRepository.java
```

### Commit 3 — `feat(auth): JWT register/login/refresh with method-level security`

```
src/main/resources/db/migration/V2__refresh_tokens.sql
  refresh_tokens(id, user_id fk, token_hash unique, family_id, issued_at, expires_at, revoked_at)
src/main/resources/db/migration/V3__user_display_name.sql
  users.display_name NOT NULL, backfilled from the email local part
common/error/ApiError.java, GlobalExceptionHandler.java, NotFoundException.java, ConflictException.java
auth/domain/RefreshToken.java, auth/repository/RefreshTokenRepository.java
auth/api/RegisterRequest.java, LoginRequest.java, TokenResponse.java, UserResponse.java
auth/api/AuthController.java               POST /api/auth/{register,login,refresh,logout}
auth/api/AgentProvisioningRequest.java     supervisor-only
auth/service/AuthService.java, JwtTokenService.java, RefreshTokenService.java,
             AppUserDetailsService.java, AccountProvisioningService.java
auth/security/SecurityConfig.java
auth/web/RefreshCookieFactory.java
auth/bootstrap/SupervisorBootstrapRunner.java
routing/api/AgentController.java           POST /api/agents (SUPERVISOR only)
routing/service/AgentProvisioningService.java
```

Behavior:

- `register` → CUSTOMER, returns access token + sets refresh cookie.
- `login` → same shape for any role.
- `refresh` → rotates the token; a consumed token revokes the chain.
- `logout` → revokes the presented refresh token and clears the cookie.
- 401/403 rendered through the same `ApiError` shape via `AuthenticationEntryPoint` /
  `AccessDeniedHandler`.
- `POST /api/agents` creates the AGENT user through `auth`'s
  `AccountProvisioningService`, then the routing agent row with skills, in one transaction.

### Commit 4 — `test(auth): Testcontainers integration tests and CI`

```
src/test/java/com/anike/contactcenter/AbstractIntegrationTest.java   singleton containers, @ServiceConnection
auth/AuthIntegrationTest.java              register → login → /api/me; 401 without token; 403 on POST /api/agents
auth/AuthServiceTest.java                  Mockito unit tests
auth/JwtTokenServiceTest.java              expiry, tampering, wrong secret
auth/RefreshTokenRotationTest.java         rotation, reuse detection, logout revocation
common/ApiErrorShapeTest.java              field errors, status codes, no stack traces
.github/workflows/ci.yml                   temurin 21, maven cache, ./mvnw -B verify on push + PR
```

### Done when

- `docker compose up -d && ./mvnw verify` passes on a clean checkout.
- At least one integration test hits real Postgres via Testcontainers: register, login,
  protected endpoint returns 401 and 403 correctly.
- CI is green.

---

## 6. Phase 2 — Routing core

**Domain:** `ChatSession` (id, customer, queue, requiredSkill, priority, status,
createdAt, assignedAgent). Status: `WAITING`, `ASSIGNED`, `ACTIVE`, `CLOSED`.

**Behavior:**

- `RoutingStrategy` interface + default implementation: filter agents that are
  `AVAILABLE` with a matching skill; order chats by priority, then longest wait; pick the
  agent with the fewest active chats.
- `AssignmentService` claiming a chat atomically — `SELECT ... FOR UPDATE SKIP LOCKED` on
  the session plus a capacity check on the agent, so no chat is assigned twice and no agent
  exceeds capacity.
- REST: create chat request, list waiting chats (supervisor), close chat.
- Re-queue: an assigned agent that does not accept before a timeout returns the chat to
  the queue (scheduled sweep, not a per-chat thread).

**Tests:** strategy unit tests (no agents, skill mismatch, priority ordering, ties,
capacity); Testcontainers concurrency test with many threads asserting zero double
assignments, run 20 times in a loop.

**Done when:** all tests pass, concurrency test run ≥20 times without failure.

## 7. Phase 3 — Real-time chat and presence

- STOMP endpoint with JWT auth on the handshake; destinations `/app/chat.send`,
  `/topic/chat/{sessionId}`, `/user/queue/assignments`.
- `messages` table; only participants may send or subscribe (enforced at subscribe and
  send, not just in the UI).
- Presence: `AVAILABLE`, `BUSY`, `OFFLINE` via STOMP; connect/disconnect and heartbeat
  tracking; disconnect marks the agent offline and re-queues active chats.
- Supervisor feed of queue depth, wait times and agent states.
- Tests: two STOMP clients (customer + agent) exchange messages; non-participant cannot
  subscribe; disconnect triggers re-queue.

Delivered as: `/app/chat.send`, `/topic/chat/{chatId}`, `/user/queue/assignments`,
`/user/queue/errors`, `/app/presence`, `/topic/supervisor/overview`, with
`GET /api/supervisor/overview` as the first paint (D20).

Status: all tests green (75/75), CI passing on main, repo public at
https://github.com/Coder02Aniket/contact-center.

## 8. Phase 4 — Frontend

- `frontend/` React + Vite: customer widget, agent console, supervisor dashboard.
- Shared API + STOMP client modules; access token in memory, refresh via cookie.
- Component tests for agent console and dashboard; frontend build + tests in CI.

Delivered as: React 19 + Vite behind one in-memory access token (refresh on boot and on a
401), one STOMP client per signed-in session, and the three views under `/`, `/agent` and
`/supervisor`. The console bootstraps from `GET /api/agents/me` and `GET /api/chats/mine`;
assignments arrive on `/user/queue/assignments` and draw their countdown from the absolute
`acceptDeadline` (Q3). The supervisor board paints `GET /api/supervisor/overview` and then
follows `/topic/supervisor/overview`.

The widget offers the `GET /api/skills` catalog as an optional topic (Q4), because a chat
may only ask for a skill that exists. Visual rules, thresholds and copy follow
`docs/design/DESIGN.md`.

Status: frontend build and component tests pass locally, and the `frontend` CI job runs
both next to `./mvnw verify`.

## 9. Phase 5 — Performance

- k6 ramp to 500 concurrent chat creations with simulated agents accepting; record
  p50/p95/p99 chat-to-assignment latency and error rate.
- Baseline recorded in `docs/performance.md` before any optimization.
- Identify the top bottleneck with evidence (query plans, metrics, profiler), fix it,
  re-run, record before/after.
- Actuator + Micrometer metrics for queue depth and assignment latency.

## 10. Phase 6 (optional) — AI agent assist

- Spring AI reply suggestions + handoff summaries over a knowledge base, behind a feature
  flag; agents always send messages themselves.
- Mocked model client in tests, no API key required.

## 11. Phase 7 — Documentation

- README: what it is, Mermaid architecture diagram, `docker compose up`, API overview,
  testing approach, performance results, design decisions and tradeoffs.
- Screenshots or a short GIF of the three views.

---

## 12. Definition of done (every phase)

- `./mvnw verify` and frontend tests pass locally and in CI.
- New behavior has unit tests; database and messaging behavior has a Testcontainers
  integration test.
- No secrets committed; config via environment variables.
- Every design decision in the phase can be explained. If something is unclear, stop and
  ask.
