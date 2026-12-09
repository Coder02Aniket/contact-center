-- Identity and routing baseline.
--
-- Phase 1 owns the table definitions; later phases extend them only through new
-- migrations. The schema is the source of truth: Hibernate runs with
-- ddl-auto=validate and will refuse to start if an entity drifts from what is here.

CREATE TABLE users (
    id            uuid PRIMARY KEY,
    email         varchar(320) NOT NULL,
    password_hash varchar(100) NOT NULL,
    role          varchar(20)  NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT users_role_check CHECK (role IN ('CUSTOMER', 'AGENT', 'SUPERVISOR'))
);

-- Emails are normalized to lower case by the application. The unique index on
-- lower(email) enforces the rule for every writer, not just the one that remembers.
CREATE UNIQUE INDEX users_email_lower_unique ON users (lower(email));

CREATE TABLE agents (
    id         uuid PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status     varchar(20) NOT NULL,
    capacity   smallint    NOT NULL DEFAULT 3,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT agents_user_unique UNIQUE (user_id),
    CONSTRAINT agents_status_check CHECK (status IN ('AVAILABLE', 'BUSY', 'OFFLINE')),
    CONSTRAINT agents_capacity_check CHECK (capacity > 0)
);

-- Routing filters on status before any skill join, so it gets its own index.
CREATE INDEX agents_status_idx ON agents (status);

CREATE TABLE skills (
    id   uuid PRIMARY KEY,
    name varchar(60) NOT NULL
);

-- "Billing" and "billing" are the same skill for routing purposes, and a duplicate
-- would silently split agents across two queues, so uniqueness is case-insensitive.
CREATE UNIQUE INDEX skills_name_lower_unique ON skills (lower(name));

CREATE TABLE agent_skills (
    agent_id uuid NOT NULL REFERENCES agents (id) ON DELETE CASCADE,
    skill_id uuid NOT NULL REFERENCES skills (id) ON DELETE CASCADE,
    CONSTRAINT agent_skills_pk PRIMARY KEY (agent_id, skill_id)
);

-- The primary key already covers lookups starting from an agent; this covers
-- "which agents have skill X", which is the routing query.
CREATE INDEX agent_skills_skill_idx ON agent_skills (skill_id);

CREATE TABLE queues (
    id         uuid PRIMARY KEY,
    name       varchar(80) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT queues_name_unique UNIQUE (name)
);
