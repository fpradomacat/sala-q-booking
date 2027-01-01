-- Scheduling: optional special indications the instructor writes for a session.
-- They are e-mailed to each person when their place is confirmed; they are not public.
ALTER TABLE session ADD COLUMN instructions VARCHAR(2000);
