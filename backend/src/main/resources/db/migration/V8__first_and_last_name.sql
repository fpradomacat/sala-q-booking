-- Identity: a person has a first name and a last name instead of one free "display name".
-- Existing rows are split at the first space; a single word becomes the first name.
ALTER TABLE app_user ADD COLUMN first_name VARCHAR(100);
ALTER TABLE app_user ADD COLUMN last_name VARCHAR(100);

UPDATE app_user
SET first_name = split_part(btrim(display_name), ' ', 1),
    last_name  = btrim(substr(btrim(display_name), length(split_part(btrim(display_name), ' ', 1)) + 1));

ALTER TABLE app_user ALTER COLUMN first_name SET NOT NULL;
ALTER TABLE app_user ALTER COLUMN last_name SET NOT NULL;
ALTER TABLE app_user DROP COLUMN display_name;
