-- PostgreSQL sample data. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation, in the documented order. No existing rows are updated.
BEGIN;
INSERT INTO follows (follower_id,followed_user_id,followed_at)
SELECT (SELECT id FROM users WHERE username='lan_12'),(SELECT id FROM users WHERE username='binh_11'),CURRENT_TIMESTAMP - INTERVAL '10 days'
WHERE NOT EXISTS (SELECT 1 FROM follows WHERE follower_id=(SELECT id FROM users WHERE username='lan_12') AND followed_user_id=(SELECT id FROM users WHERE username='binh_11'));
INSERT INTO follows (follower_id,followed_user_id,followed_at)
SELECT (SELECT id FROM users WHERE username='binh_11'),(SELECT id FROM users WHERE username='lan_12'),CURRENT_TIMESTAMP - INTERVAL '10 days'
WHERE NOT EXISTS (SELECT 1 FROM follows WHERE follower_id=(SELECT id FROM users WHERE username='binh_11') AND followed_user_id=(SELECT id FROM users WHERE username='lan_12'));
INSERT INTO follows (follower_id,followed_user_id,followed_at)
SELECT (SELECT id FROM users WHERE username='ha_mod'),(SELECT id FROM users WHERE username='lan_12'),CURRENT_TIMESTAMP - INTERVAL '10 days'
WHERE NOT EXISTS (SELECT 1 FROM follows WHERE follower_id=(SELECT id FROM users WHERE username='ha_mod') AND followed_user_id=(SELECT id FROM users WHERE username='lan_12'));
INSERT INTO follows (follower_id,followed_user_id,followed_at)
SELECT (SELECT id FROM users WHERE username='nam_banned'),(SELECT id FROM users WHERE username='lan_12'),CURRENT_TIMESTAMP - INTERVAL '10 days'
WHERE NOT EXISTS (SELECT 1 FROM follows WHERE follower_id=(SELECT id FROM users WHERE username='nam_banned') AND followed_user_id=(SELECT id FROM users WHERE username='lan_12'));

COMMIT;
