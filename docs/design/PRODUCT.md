# Product definition — Contact Center Routing Platform

Companion document: [`DESIGN.md`](./DESIGN.md). This file says what the product is and who
it is for; `DESIGN.md` says what it looks like and how the tokens work. Where the two
disagree about behaviour, `PLAN.md` and the code win and both documents get corrected.

---

## 1. Product and offer

A contact center that routes customer chats to the right agent and shows the room while it
happens. Customers open a chat panel embedded in a site and get queued by skill and
priority; agents accept work from a console with a countdown, see who they are talking to,
and reply in real time; supervisors watch queue depth, wait times and agent load change
second by second, and can see which waiting chat has been waiting longest. The offer is
legibility under load: one screen that answers "what needs attention right now" for each of
the three people in the loop, built on a real routing core (skill match, priority, longest
wait, atomic assignment, capacity, accept/requeue timeout, STOMP) rather than a mockup. It
is a portfolio build, so everything visible must be justified by something the backend
actually does.

---

## 2. The two audiences

### A. The customer (public chat widget)

Opened mid-task, usually on a phone, often because something is broken or overdue. They
did not come here to use our product; they came to finish their task. They are one step
from abandoning to email or to the competitor.

**What they need:** to know whether waiting is worth it, to say what is wrong in one
message, and to have evidence that a person received it.

**Context:** unknown host page design, unknown browser, 360–430 px viewport, one hand,
possibly outdoors, possibly on a slow connection, possibly annoyed.

**Cost of failure:** they close the panel and the queue loses the only moment where the
customer was willing to talk.

### B. Staff — two roles, one operations surface

**Agent.** Sits in the console for a whole shift with two to three chats open at capacity.
The routing algorithm decides what they see and when; their job is to be fast, not to
search.

**What they need:** to know within two seconds what to do next; to accept or refuse an
assignment before the timeout without losing the conversation they are already typing; to
read context before replying; to never miss a message; and to be honest about whether they
are available.

**Cost of failure:** an unanswered customer, a message sent to the wrong conversation, or an
agent marked available while they are actually away — which silently poisons the routing
decisions for everyone in the queue.

**Supervisor.** Watches a floor of roughly 10–40 agents, mostly at a desktop, and
intervenes when a queue starts to fail. They are not reading one conversation; they are
scanning for the outlier.

**What they need:** which queue is degrading, which chat has been waiting too long, who is
at capacity, and whether the live feed is actually live. At a glance, without clicking.

**Cost of failure:** a queue that quietly grows for ten minutes before anyone notices.

---

## 3. Primary jobs per view

| View | Primary job | The screen is working when… |
|---|---|---|
| Customer widget | "Tell a person what is wrong and know they got it." | The customer can send one message and see it acknowledged in under 30 seconds of interaction. |
| Agent console — assignment | "Decide: take this or let it go back." | Accept is one obvious target, readable in one look, with the remaining time visible in text. |
| Agent console — conversation | "Answer this person without losing the other two." | The transcript, the composer and the customer context are visible at once, with the active chat obvious. |
| Agent console — availability | "Say truthfully whether I can take more work." | The current state is readable from across the desk and changes in one interaction. |
| Supervisor — queues | "Where is it backing up?" | Per-queue depth and longest wait are comparable without reading numbers twice. |
| Supervisor — waiting chats | "What has waited longest at the highest priority?" | Ordering is self-evident and the worst offender is visually distinct. |
| Supervisor — agents | "Who is stuck, who is free, who is gone?" | State and load per agent in one row, sortable by eye. |

---

## 4. Key tasks

Frequency is per shift, per role. These are the tasks that must be flawless; everything
else is secondary.

| # | Task | Role | Frequency | Steps | Notes |
|---|---|---|---|---|---|
| T1 | Start a chat and wait | Customer | 1× | Open panel → see queue state → type → send → see it acknowledged | The wait state is a real screen, not a spinner. |
| T2 | Accept an incoming chat | Agent | 20–60× | Assignment appears → read queue/priority → Accept | Must not steal focus from the composer of the current chat. |
| T3 | Let an assignment time out / return it | Agent | 2–5× | Ignore, or press "Send back to queue" | Server decides the timeout; the UI only displays it. |
| T4 | Read context, then reply | Agent | 100–200× | Select conversation → scan context → type → send | Enter/⌘Enter behaviour is defined in `DESIGN.md` §7.5. |
| T5 | Change availability | Agent | 2–6× | Open status control → pick state | Going offline with active chats is allowed but must be explained. |
| T6 | Spot a degrading queue | Supervisor | Continuous | Scan queue strip → compare longest wait → open waiting list | No clicking required for the first read. |
| T7 | Identify the oldest high-priority chat | Supervisor | 5–20× | Scan waiting table → note priority + wait | Ordering is priority, then longest wait (matches the routing strategy). |
| T8 | Find an agent at capacity or offline | Supervisor | 5–20× | Scan agent table → filter by state | Uses the same status vocabulary as the agent console. |
| T9 | Recover from a dropped connection | All | Rare | See the banner → keep working or wait | Messages must not silently disappear. |

---

## 5. What is real vs what is assumed

### Real — implemented or explicitly in the plan

- Skill-based routing; priority ordering; longest-wait tie-break; fewest-active-chats
  selection (Phase 2).
- Atomic assignment with capacity check (`SELECT … FOR UPDATE SKIP LOCKED`); no double
  assignment (Phase 2).
- Accept timeout that returns an unaccepted chat to the queue via a scheduled sweep
  (Phase 2).
- Live updates over STOMP: `/topic/chat/{sessionId}`, `/user/queue/assignments`,
  `/app/chat.send`, JWT on handshake (Phase 3).
- Presence: `AVAILABLE`, `BUSY`, `OFFLINE`; disconnect marks the agent offline and requeues
  active chats (Phase 3).
- Supervisor feed: queue depth, wait times, agent states (Phase 3).
- JWT access token in memory, refresh via `httpOnly` cookie, rotation with reuse detection.
- Agent `capacity` exists in the schema (`agents.capacity`, default 3).
- Roles `CUSTOMER`, `AGENT`, `SUPERVISOR`; agent and supervisor accounts are provisioned by
  a supervisor, never self-registered.

### Assumed — design depends on it, the code does not prove it yet

Every one of these is a question for the owner, not a licence to invent. Until it is
answered, the UI must degrade to the safe version on the right.

| Assumption | Design default | If false |
|---|---|---|
| Accept timeout duration | 20 s, displayed from the API — never hardcoded in copy | Copy says "Accept this chat" with no number. |
| Wait thresholds for the 3 px wait bar | 60 s (calm) / 180 s (attention), per-queue configurable | Bar uses a single neutral fill and only the numeric wait carries meaning. |
| Priority is an ordered small integer | Rendered as `P1`/`P2`/`P3` in a fixed 26 px slot; no invented labels | Render the raw value in the same slot; never map to "High/Medium/Low" in the UI. |
| Customer sees queue position or estimated wait | **Not shown.** The widget shows elapsed wait only, counted locally from the request time | Nothing to remove; the strip already only needs elapsed time. |
| Agent display name | `users.display_name`, supplied at registration or provisioning; derived from the email local part when omitted | Always present in responses, so the customer widget never shows an agent's email. |
| "Send back to queue" button in the assignment strip | Omitted if no explicit decline endpoint ships | Without it the strip has one action (Accept) and the timeout is the only way to decline — the countdown then carries the full message. |
| Queue ↔ skill relationship | Not in the schema (`queues` has only a name) | Do not render "required skill" on a queue; skills are shown per agent and per chat session. |
| Chat transcript pagination | First page returned with the session; older messages on demand | If not paginated, the transcript must still scroll without a "load more" affordance. |
| Notification of new assignment when the tab is backgrounded | In-tab only (title + favicon count). No sound, no Web Push | Do not draw browser permission prompts. |

### Data the UI must not promise

The backend has no order history, no CRM record, no customer name, no phone number, no
sentiment, no SLA. The agent's "customer context" pane therefore shows: identifier (email),
account age (`users.created_at`), prior chats in this session's queue if the API exposes
them, and the queue/skill this chat was routed on. It must not show placeholder skeletons
implying richer data exists.

---

## 6. Non-goals

Out of scope for this product and for Phase 4. Do not design affordances for them, not even
disabled ones.

- **Channels:** voice, email, SMS, social. Chat only.
- **Analytics:** historical reports, exports, CSAT, forecasting, staffing.
- **Supervision features beyond observation:** no whisper, barge-in, transfer, reassignment
  by the supervisor, or agent-to-agent handoff (the domain has no transfer operation).
- **Admin UI:** provisioning agents, queues and skills stays API-only.
- **AI assist:** Phase 6 and optional. No suggestion panel, no summary button, no "AI" copy.
- **Rich messages:** attachments, images, emoji picker, canned responses, typing indicators,
  read receipts. The message model is text.
- **Notifications:** sound, desktop push, email transcripts.
- **Theming:** no dark mode and no white-label palette in Phase 4. One light theme
  (rationale in `DESIGN.md` §1).
- **Localization:** English only; timestamps in the viewer's local time zone, 24-hour clock.

---

## 7. Content gaps

Questions that block final copy or layout. Owning a gap here is better than inventing an
answer in the UI.

| # | Gap | Why it matters | Interim behaviour |
|---|---|---|---|
| C1 | No seed data for queues, skills or agents | Every screen is empty on a fresh clone; the demo has nothing to show | Ship a Flyway dev seed or a documented `curl` script before the frontend demo. Design must survive empty states regardless. |
| C2 | ~~No display name field on `users`~~ **Resolved in Phase 1**: `display_name` is NOT NULL, backfilled from the email local part | Removes the risk of an agent's email reaching a customer | Use `displayName` from every user/agent response. |
| C3 | Queue↔skill mapping is absent from the schema | The supervisor queue tile cannot say what the queue needs; the widget header cannot promise the right specialist | Queue tiles show name + depth + wait only. |
| C4 | Accept timeout not specified | Copy and the countdown length are unknown | Read the duration from the API; never print "20 seconds" as a literal. |
| C5 | Wait thresholds / SLA target per queue not modelled | "Overdue" needs a definition; "SLA" is a claim we cannot make | Use the design default above; the UI word is "waiting", never "breach". |
| C6 | No long-press/menu affordances defined for conversation list | Actions like close chat live under supervisor/API control | Show no per-row menu until an endpoint exists. Close-chat is an explicit button in the chat header only if the endpoint is exposed to the role. |
| C7 | Ontology of "requeued after timeout" | The supervisor cannot tell why a chat's wait reset | Only show requeue as a transcript system line if the backend emits it; otherwise show nothing and let the wait reset silently. |
| C8 | Host-page integration (iframe vs shadow DOM) undecided | Decides font loading, focus trapping, CSS isolation and whether the widget can size to the page | Design assumes an isolated container whose width it controls; note it in the Phase 4 plan. |
| C9 | No privacy/consent copy | A chat collects personal data; most sites need a line about it | Leave a single 60-character slot in the widget footer, content owned by the site owner. |
| C10 | Time zone source | Agents and customers may be in different zones | Render ISO instants in the browser's zone; never print "server time". |

---

## 8. Accessibility target

**WCAG 2.2 Level AA**, verified not assumed: axe clean plus a keyboard-only pass, per view,
at 1440 px and 360 px, before the demo is recorded.

Product-specific commitments beyond the baseline:

- **1.4.3 / 1.4.11** — every text pair is listed with its measured ratio in `DESIGN.md` §2;
  control boundaries reach 3:1. Status is never colour alone: each state has a word and a
  pip shape.
- **2.4.11 Focus Not Obscured** — banners and the assignment strip must never cover the
  focused element; the composer stays visible when the on-screen keyboard is open.
- **2.5.8 Target Size** — 44×44 CSS px on touch surfaces and in the widget at every width;
  32×32 minimum for desktop pointer targets.
- **2.2.1 Timing Adjustable** — the accept timeout is server-authoritative and cannot be
  extended by the agent. This is a deliberate tradeoff, recorded here so it is not mistaken
  for an oversight: the product rule is that a waiting customer outranks an agent's
  indecision. Compensation: the remaining time is always visible in text, announced at 10 s
  and 5 s only, and a requeued chat keeps its place.
- **4.1.3 Status Messages** — one polite live region for queue/agent updates, one for chat
  messages in a non-focused conversation ("1 new message from Billing"). The countdown is
  *not* announced every second.
- **2.3.1** — nothing flashes; the only looping motion is a spinner and the countdown bar,
  both under 3 Hz and both removable under `prefers-reduced-motion`.
- **1.4.4 / 1.4.10** — 200 % zoom and 320 px reflow without loss of content; type sizes ship
  in `rem`.
- **3.3.1 / 3.3.3** — errors name what happened and what to do, in the product's voice, inline
  next to the failed message.

---

## 9. Success criteria for the demo

The demo is a five-minute screen recording plus a reviewer following these checks. It
passes when all of them hold.

1. **Live, no refresh.** A chat created while the supervisor view is open appears in the
   waiting table within 1 s, in the correct priority position, without layout shift.
2. **Assignment loop.** From the assignment appearing, an agent accepts in ≤ 2 interactions
   and the customer sees the join event within 1 s.
3. **Timeout is visible, not mysterious.** With no acceptance, the chat returns to the queue
   and the agent's strip explains it in one sentence. The supervisor sees the wait restart.
4. **Capacity is respected in the UI.** An agent at `capacity` shows `3/3` and cannot be
   offered another chat; the display and the routing agree.
5. **Failure is designed.** With the network disabled for 10 s: the banner appears, the
   composer switches to "not sending", a failed message keeps its text and offers retry, and
   on reconnect it is sent once — no duplicate in the transcript.
6. **Empty states are populated, not decorative.** The reviewer can name the state of every
   screen (empty queue, no agents online, nothing assigned) from the copy alone.
7. **Keyboard.** Accept → reply → send is completed without a pointer; focus is visible at
   every step and never hidden behind a banner.
8. **Legibility.** At 360 px, the countdown and the oldest-wait figure are readable without
   zoom; all contrast pairs match the table in `DESIGN.md`.
9. **Honesty.** Nothing on screen claims a capability in §6. Spot-check: no attachment icon,
   no typing indicator, no "AI", no SLA language.

---

## 10. Relationship to DESIGN.md

`DESIGN.md` is normative for tokens, layout and states. When an implementation question is
not answered there, the answer is "use the closest existing token, and raise it for the
document" — not a new colour, a new radius, or a new card.
