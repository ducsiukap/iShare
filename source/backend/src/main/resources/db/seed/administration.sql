-- PostgreSQL sample data. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation, in the documented order. No existing rows are updated.
BEGIN;
INSERT INTO report_cases (target_type,status,opened_at,is_ban_request,reported_user_id,conclusion_reason,concluded_at,concluded_by_id)
SELECT 'USER','RESOLVED',CURRENT_TIMESTAMP - INTERVAL '2 days',true,(SELECT id FROM users WHERE username='nam_banned'),'Vi phạm quy tắc ứng xử nhiều lần.',CURRENT_TIMESTAMP - INTERVAL '1 day',(SELECT id FROM users WHERE username='ha_mod')
WHERE NOT EXISTS (SELECT 1 FROM report_cases WHERE reported_user_id=(SELECT id FROM users WHERE username='nam_banned') AND conclusion_reason='Vi phạm quy tắc ứng xử nhiều lần.');
INSERT INTO bans (kind,duration,started_at,reason,status,report_case_id,banned_user_id,banned_by_id)
SELECT 'TEMPORARY',30,CURRENT_TIMESTAMP - INTERVAL '1 day','Tạm khóa do tiếp tục vi phạm quy tắc ứng xử.','ACTIVE',(SELECT id FROM report_cases WHERE reported_user_id=(SELECT id FROM users WHERE username='nam_banned') AND conclusion_reason='Vi phạm quy tắc ứng xử nhiều lần.' ORDER BY id LIMIT 1),(SELECT id FROM users WHERE username='nam_banned'),(SELECT id FROM users WHERE username='ha_mod')
WHERE NOT EXISTS (SELECT 1 FROM bans WHERE banned_user_id=(SELECT id FROM users WHERE username='nam_banned') AND reason='Tạm khóa do tiếp tục vi phạm quy tắc ứng xử.');

COMMIT;
