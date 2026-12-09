-- Chat transcript.
--
-- Messages keep their chat and sender as plain UUID columns with real foreign keys.
-- The chat row already records who is allowed in the room; a message only needs to say
-- who said what. ON DELETE CASCADE means a deleted chat cannot leave orphaned text.
--
-- The body check is deliberately in the database as well as in the domain: the 4000
-- character limit is a product rule, and a future writer that forgets to validate should
-- fail loudly rather than store an unbounded payload.

CREATE TABLE messages (
    id         uuid PRIMARY KEY,
    chat_id    uuid        NOT NULL REFERENCES chat_sessions (id) ON DELETE CASCADE,
    sender_id  uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    body       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT messages_body_check CHECK (char_length(btrim(body)) BETWEEN 1 AND 4000)
);

-- Transcript reads always ask for one chat in send order. The id tiebreak keeps the
-- order total when two messages share a timestamp.
CREATE INDEX messages_chat_created_idx ON messages (chat_id, created_at, id);
