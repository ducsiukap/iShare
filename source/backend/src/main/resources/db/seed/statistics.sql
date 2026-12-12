-- PostgreSQL sample data. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation, in the documented order. No existing rows are updated.
BEGIN;
INSERT INTO badges (name,threshold)
SELECT 'Người chia sẻ kiến thức',10
WHERE NOT EXISTS (SELECT 1 FROM badges WHERE name='Người chia sẻ kiến thức');
INSERT INTO earned_badges (user_id,badge_id,achieved_at)
SELECT (SELECT id FROM users WHERE username='lan_12'),(SELECT id FROM badges WHERE name='Người chia sẻ kiến thức' ORDER BY id LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '7 days'
WHERE NOT EXISTS (SELECT 1 FROM earned_badges WHERE user_id=(SELECT id FROM users WHERE username='lan_12') AND badge_id=(SELECT id FROM badges WHERE name='Người chia sẻ kiến thức' ORDER BY id LIMIT 1));

COMMIT;
