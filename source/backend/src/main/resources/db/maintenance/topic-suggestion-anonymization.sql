-- G15 approved; run only against an explicitly reviewed populated target schema.
-- Hibernate creates new schemas with nullable links; it may not relax old NOT NULL constraints.
BEGIN;
ALTER TABLE topic_suggestions ALTER COLUMN post_id DROP NOT NULL;
ALTER TABLE topic_suggestions ALTER COLUMN author_id DROP NOT NULL;
COMMIT;
