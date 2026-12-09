-- Routing core: chat sessions and the agent load counter.
--
-- Capacity is a counter on agents, not a COUNT over chat_sessions. The assigner claims
-- a chat and reserves agent capacity in one transaction, and
-- "UPDATE agents SET active_chats = active_chats + 1 WHERE active_chats < capacity" is a
-- single-row atomic operation. A COUNT would mean locking the agent row and reading
-- another table while holding it, which turns an easy invariant into a lock-ordering
-- argument. The counter is only safe because every state transition that ends an
-- assignment decrements it; that is enforced in ChatDataService and
-- AssignmentTimeoutRequeuer.

ALTER TABLE agents ADD COLUMN active_chats integer NOT NULL DEFAULT 0;

ALTER TABLE agents
    ADD CONSTRAINT agents_active_chats_check CHECK (active_chats >= 0 AND active_chats <= capacity);

CREATE TABLE chat_sessions (
    id                uuid PRIMARY KEY,
    customer_id       uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    queue_id          uuid        REFERENCES queues (id) ON DELETE SET NULL,
    required_skill_id uuid        REFERENCES skills (id) ON DELETE SET NULL,
    priority          integer     NOT NULL DEFAULT 3,
    status            varchar(20) NOT NULL,
    assigned_agent_id uuid        REFERENCES agents (id) ON DELETE SET NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),
    assigned_at       timestamptz,
    accepted_at       timestamptz,
    closed_at         timestamptz,
    CONSTRAINT chat_sessions_status_check CHECK (status IN ('WAITING', 'ASSIGNED', 'ACTIVE', 'CLOSED')),
    CONSTRAINT chat_sessions_priority_check CHECK (priority BETWEEN 1 AND 5),
    -- A WAITING chat has no agent; an in-progress chat always has one. CLOSED keeps
    -- whatever assignment it ended with, which is what the transcript needs later.
    CONSTRAINT chat_sessions_assignment_check CHECK (
        (status = 'WAITING' AND assigned_agent_id IS NULL)
            OR (status IN ('ASSIGNED', 'ACTIVE') AND assigned_agent_id IS NOT NULL)
            OR status = 'CLOSED'
    )
);

-- The claim query is "WHERE status = 'WAITING' ORDER BY priority, created_at", so this
-- partial index matches it exactly and stays small as chats are closed.
CREATE INDEX chat_sessions_waiting_idx
    ON chat_sessions (priority, created_at)
    WHERE status = 'WAITING';

-- The timeout sweeper only ever looks at unaccepted assignments.
CREATE INDEX chat_sessions_assigned_idx
    ON chat_sessions (assigned_at)
    WHERE status = 'ASSIGNED';

CREATE INDEX chat_sessions_customer_idx ON chat_sessions (customer_id);
CREATE INDEX chat_sessions_agent_idx ON chat_sessions (assigned_agent_id);
