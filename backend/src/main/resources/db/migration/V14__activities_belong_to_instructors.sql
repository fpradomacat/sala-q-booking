-- An activity now belongs to the instructor who created it: there is no shared catalogue, and two
-- instructors teaching "yoga" have two activities. The picture moves with it (one per activity).

ALTER TABLE activity ADD COLUMN owner_id UUID;

-- Existing activities go to the instructor of their earliest session. Where several instructors
-- shared one, the later sessions keep pointing at it (history is not rewritten).
UPDATE activity a
SET owner_id = (SELECT s.instructor_id FROM session s WHERE s.activity_id = a.id ORDER BY s.starts_at, s.id LIMIT 1);

-- Nobody ever scheduled these and nobody owns them.
DELETE FROM activity WHERE owner_id IS NULL;

ALTER TABLE activity ALTER COLUMN owner_id SET NOT NULL;
CREATE INDEX activity_owner_idx ON activity (owner_id);

-- One picture per activity, the owner's; the administrator's default goes away.
DELETE FROM activity_photo p USING activity a WHERE a.id = p.activity_id AND p.owner_id <> a.owner_id;
DELETE FROM activity_photo p WHERE NOT EXISTS (SELECT 1 FROM activity a WHERE a.id = p.activity_id);
ALTER TABLE activity_photo DROP CONSTRAINT activity_photo_pkey;
ALTER TABLE activity_photo DROP COLUMN owner_id;
ALTER TABLE activity_photo ADD PRIMARY KEY (activity_id);
