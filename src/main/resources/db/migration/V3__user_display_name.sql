-- A person's name is not derivable from an email address, and the customer-facing
-- widget must not show an agent's email, so the label is stored.
-- Existing rows are backfilled before the NOT NULL is applied.

ALTER TABLE users ADD COLUMN display_name varchar(80);

UPDATE users
SET display_name = left(split_part(email, '@', 1), 80)
WHERE display_name IS NULL;

ALTER TABLE users ALTER COLUMN display_name SET NOT NULL;
