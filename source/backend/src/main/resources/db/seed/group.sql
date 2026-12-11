-- PostgreSQL sample data. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation, in the documented order. No existing rows are updated.
BEGIN;
INSERT INTO groups (name,description,privacy,is_pre_approval_on,is_anonymous_on,created_at,is_deleted,mod_state,invite_link,creator_id)
SELECT 'Ôn thi Toán 12','Trao đổi lời giải và kế hoạch ôn tập.','PRIVATE',true,false,CURRENT_TIMESTAMP - INTERVAL '60 days',false,'NORMAL','sample-toan12-2026',(SELECT id FROM users WHERE username='lan_12')
WHERE NOT EXISTS (SELECT 1 FROM groups WHERE invite_link='sample-toan12-2026');
INSERT INTO group_members (group_id,user_id,role,joined_at,mod_appointed_at)
SELECT (SELECT id FROM groups WHERE invite_link='sample-toan12-2026'),(SELECT id FROM users WHERE username='lan_12'),'OWNER',CURRENT_TIMESTAMP - INTERVAL '45 days',NULL
WHERE NOT EXISTS (SELECT 1 FROM group_members WHERE group_id=(SELECT id FROM groups WHERE invite_link='sample-toan12-2026') AND user_id=(SELECT id FROM users WHERE username='lan_12'));
INSERT INTO group_members (group_id,user_id,role,joined_at,mod_appointed_at)
SELECT (SELECT id FROM groups WHERE invite_link='sample-toan12-2026'),(SELECT id FROM users WHERE username='ha_mod'),'GROUP_MOD',CURRENT_TIMESTAMP - INTERVAL '45 days',CURRENT_TIMESTAMP - INTERVAL '30 days'
WHERE NOT EXISTS (SELECT 1 FROM group_members WHERE group_id=(SELECT id FROM groups WHERE invite_link='sample-toan12-2026') AND user_id=(SELECT id FROM users WHERE username='ha_mod'));
INSERT INTO group_members (group_id,user_id,role,joined_at,mod_appointed_at)
SELECT (SELECT id FROM groups WHERE invite_link='sample-toan12-2026'),(SELECT id FROM users WHERE username='binh_11'),'MEMBER',CURRENT_TIMESTAMP - INTERVAL '45 days',NULL
WHERE NOT EXISTS (SELECT 1 FROM group_members WHERE group_id=(SELECT id FROM groups WHERE invite_link='sample-toan12-2026') AND user_id=(SELECT id FROM users WHERE username='binh_11'));

COMMIT;
