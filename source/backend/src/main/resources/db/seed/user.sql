-- PostgreSQL sample data. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation, in the documented order. No existing rows are updated.
BEGIN;
-- Shared sample password for password-enabled accounts: UserDemo!2026
-- Emails: <key>@example.com. Names are fictional; do not deliver email to them.
-- Google subjects are synthetic and cannot authenticate with a real Google account.
-- No live access/refresh token or provider object is manufactured.
INSERT INTO policy_versions (version,content,released_at)
SELECT '2026.10','Chính sách cộng đồng iShare: tôn trọng người học, bảo vệ thông tin cá nhân.',CURRENT_TIMESTAMP - INTERVAL '70 days'
WHERE NOT EXISTS (SELECT 1 FROM policy_versions WHERE version='2026.10');
INSERT INTO policy_versions (version,content,released_at)
SELECT '2026.12','Chính sách cộng đồng iShare: sử dụng thông tin cho tài khoản và học tập; tôn trọng quyền riêng tư, quyền yêu cầu xóa dữ liệu.',CURRENT_TIMESTAMP - INTERVAL '1 days'
WHERE NOT EXISTS (SELECT 1 FROM policy_versions WHERE version='2026.12');
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'minh_admin@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','minh_admin','Trần Quang Minh','ADMIN','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '90 days',true,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='minh_admin@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='minh_admin@example.com'),NULL,'Yêu thích Toán học và chia sẻ cách giải bài.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='minh_admin@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='minh_admin@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='minh_admin@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'ha_mod@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','ha_mod','Nguyễn Thu Hà','MODERATOR','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '91 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='ha_mod@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='ha_mod@example.com'),NULL,'Cùng nhau học tốt mỗi ngày.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='ha_mod@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='ha_mod@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='ha_mod@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'lan_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','lan_12','Phạm Ngọc Lan','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '92 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='lan_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='lan_12@example.com'),NULL,'Đang chuẩn bị cho kỳ thi tốt nghiệp.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='lan_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='lan_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='lan_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'binh_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','binh_11','Lê Quốc Bình','USER','ACTIVE','SETUP_COMPLETED','sample-sub-binh_11',NULL,CURRENT_TIMESTAMP - INTERVAL '93 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='binh_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='binh_11@example.com'),NULL,'Yêu thích Toán học và chia sẻ cách giải bài.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='binh_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='binh_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='binh_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'an_google@example.com',NULL,NULL,'Vũ Hoài An','USER','ACTIVE','EMAIL_VERIFIED','sample-sub-an_google',NULL,CURRENT_TIMESTAMP - INTERVAL '94 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='an_google@example.com');
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='an_google@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='an_google@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'mai_email@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb',NULL,'Đỗ Ngọc Mai','USER','ACTIVE','NONE',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '95 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='mai_email@example.com');
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='mai_email@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='mai_email@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'tuan_setup@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb',NULL,'Nguyễn Anh Tuấn','USER','ACTIVE','EMAIL_VERIFIED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '96 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='tuan_setup@example.com');
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='tuan_setup@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='tuan_setup@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'linh_policy@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','linh_policy','Trần Khánh Linh','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '97 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='linh_policy@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='linh_policy@example.com'),NULL,'Cùng nhau học tốt mỗi ngày.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='linh_policy@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='linh_policy@example.com'),(SELECT id FROM policy_versions WHERE version='2026.10' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='linh_policy@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.10' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'nam_banned@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','nam_banned','Phan Hải Nam','USER','BANNED','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '98 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='nam_banned@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='nam_banned@example.com'),NULL,'Đang chuẩn bị cho kỳ thi tốt nghiệp.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='nam_banned@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='nam_banned@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='nam_banned@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'huy_return@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','huy_return','Đặng Đức Huy','USER','DEACTIVATED','SETUP_COMPLETED',NULL,CURRENT_TIMESTAMP - INTERVAL '1 days',CURRENT_TIMESTAMP - INTERVAL '99 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='huy_return@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='huy_return@example.com'),NULL,'Yêu thích Toán học và chia sẻ cách giải bài.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='huy_return@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='huy_return@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='huy_return@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'trang_warning@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','trang_warning','Bùi Thu Trang','USER','DEACTIVATED','SETUP_COMPLETED',NULL,CURRENT_TIMESTAMP - INTERVAL '13 days',CURRENT_TIMESTAMP - INTERVAL '100 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='trang_warning@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='trang_warning@example.com'),NULL,'Cùng nhau học tốt mỗi ngày.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='trang_warning@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='trang_warning@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='trang_warning@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'khoa_overdue@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','khoa_overdue','Hoàng Minh Khoa','USER','DEACTIVATED','SETUP_COMPLETED',NULL,CURRENT_TIMESTAMP - INTERVAL '15 days',CURRENT_TIMESTAMP - INTERVAL '101 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='khoa_overdue@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='khoa_overdue@example.com'),NULL,'Đang chuẩn bị cho kỳ thi tốt nghiệp.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='khoa_overdue@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='khoa_overdue@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='khoa_overdue@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT NULL,NULL,'thao_deleted',NULL,'USER','DELETED','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '102 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username='thao_deleted');
INSERT INTO magic_links (user_id,purpose,token,sent_at,is_used)
SELECT (SELECT id FROM users WHERE email='mai_email@example.com'),'EMAIL_VERIFICATION','e23afdc8c6975688a2ed7f0371aec3d755670f33e46af7cd5f4d8f0b1002ca4c',CURRENT_TIMESTAMP - INTERVAL '10 minutes',false
WHERE NOT EXISTS (SELECT 1 FROM magic_links WHERE token='e23afdc8c6975688a2ed7f0371aec3d755670f33e46af7cd5f4d8f0b1002ca4c');
INSERT INTO magic_links (user_id,purpose,token,sent_at,is_used)
SELECT (SELECT id FROM users WHERE email='mai_email@example.com'),'EMAIL_VERIFICATION','b04a799cf9debdeef3fe66777548844b0bc3a006a1cc57413f099a5b8413b602',CURRENT_TIMESTAMP - INTERVAL '2 hours',true
WHERE NOT EXISTS (SELECT 1 FROM magic_links WHERE token='b04a799cf9debdeef3fe66777548844b0bc3a006a1cc57413f099a5b8413b602');
INSERT INTO magic_links (user_id,purpose,token,sent_at,is_used)
SELECT (SELECT id FROM users WHERE email='lan_12@example.com'),'PASSWORD_RESET','6e4d3733e1a6adffc10fae255429ccc6b2b1580291e741b75d8a24f89b505697',CURRENT_TIMESTAMP - INTERVAL '2 hours',false
WHERE NOT EXISTS (SELECT 1 FROM magic_links WHERE token='6e4d3733e1a6adffc10fae255429ccc6b2b1580291e741b75d8a24f89b505697');
INSERT INTO magic_links (user_id,purpose,token,sent_at,is_used)
SELECT (SELECT id FROM users WHERE email='binh_11@example.com'),'PASSWORD_RESET','af668c683d922b853fdca8d69b684c1f4ee885278ba06f9e9a4f934b8ed66cac',CURRENT_TIMESTAMP - INTERVAL '1 day',true
WHERE NOT EXISTS (SELECT 1 FROM magic_links WHERE token='af668c683d922b853fdca8d69b684c1f4ee885278ba06f9e9a4f934b8ed66cac');
INSERT INTO reactivation_codes (user_id,code,sent_at,failed_attempt_count)
SELECT (SELECT id FROM users WHERE username='huy_return'),'482193',CURRENT_TIMESTAMP - INTERVAL '2 minutes',0
WHERE NOT EXISTS (SELECT 1 FROM reactivation_codes WHERE user_id=(SELECT id FROM users WHERE username='huy_return') AND code='482193');
INSERT INTO reactivation_codes (user_id,code,sent_at,failed_attempt_count)
SELECT (SELECT id FROM users WHERE username='trang_warning'),'719352',CURRENT_TIMESTAMP - INTERVAL '20 minutes',5
WHERE NOT EXISTS (SELECT 1 FROM reactivation_codes WHERE user_id=(SELECT id FROM users WHERE username='trang_warning') AND code='719352');
INSERT INTO user_warning_statuses (user_id,warning_count,probation_ends_at,ban_ends_at)
SELECT (SELECT id FROM users WHERE username='lan_12'),0,NULL,NULL
WHERE NOT EXISTS (SELECT 1 FROM user_warning_statuses WHERE user_id=(SELECT id FROM users WHERE username='lan_12'));
INSERT INTO user_warning_statuses (user_id,warning_count,probation_ends_at,ban_ends_at)
SELECT (SELECT id FROM users WHERE username='binh_11'),1,CURRENT_TIMESTAMP + INTERVAL '30 days',NULL
WHERE NOT EXISTS (SELECT 1 FROM user_warning_statuses WHERE user_id=(SELECT id FROM users WHERE username='binh_11'));
INSERT INTO user_warning_statuses (user_id,warning_count,probation_ends_at,ban_ends_at)
SELECT (SELECT id FROM users WHERE username='nam_banned'),3,CURRENT_TIMESTAMP + INTERVAL '30 days',CURRENT_TIMESTAMP + INTERVAL '29 days'
WHERE NOT EXISTS (SELECT 1 FROM user_warning_statuses WHERE user_id=(SELECT id FROM users WHERE username='nam_banned'));
INSERT INTO login_sessions (user_id,device,access_expires_at,refresh_token,refresh_expires_at)
SELECT (SELECT id FROM users WHERE username='lan_12'),'Chrome trên Windows',CURRENT_TIMESTAMP - INTERVAL '31 days','24798125c7694d465214288128e62eb3ab4bb9accf6cf90056af14f83e272ca2',CURRENT_TIMESTAMP - INTERVAL '1 day'
WHERE NOT EXISTS (SELECT 1 FROM login_sessions WHERE refresh_token='24798125c7694d465214288128e62eb3ab4bb9accf6cf90056af14f83e272ca2');
INSERT INTO refresh_token_history (token_hash,user_snapshot_id,source_sid,used_at)
SELECT '80040f381fe27fd68aae26fa462b453207f416d6e27f2986805544c55bc0ad64',(SELECT id FROM users WHERE username='lan_12'),(SELECT id FROM login_sessions WHERE refresh_token='24798125c7694d465214288128e62eb3ab4bb9accf6cf90056af14f83e272ca2'),CURRENT_TIMESTAMP - INTERVAL '32 days'
WHERE NOT EXISTS (SELECT 1 FROM refresh_token_history WHERE token_hash='80040f381fe27fd68aae26fa462b453207f416d6e27f2986805544c55bc0ad64');
INSERT INTO user_asset_cleanup_plans (user_id,legacy_fingerprint,complete)
SELECT (SELECT id FROM users WHERE username='thao_deleted'),NULL,true
WHERE NOT EXISTS (SELECT 1 FROM user_asset_cleanup_plans WHERE user_id=(SELECT id FROM users WHERE username='thao_deleted'));
INSERT INTO user_avatar_assets (user_id,public_id,state,url,bytes,content_type,claim_token,created_at,cleanup_plan_id)
SELECT (SELECT id FROM users WHERE username='thao_deleted'),'sample-retired-avatar-thao','DELETED',NULL,0,NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '30 days',(SELECT id FROM user_asset_cleanup_plans WHERE user_id=(SELECT id FROM users WHERE username='thao_deleted'))
WHERE NOT EXISTS (SELECT 1 FROM user_avatar_assets WHERE public_id='sample-retired-avatar-thao');

COMMIT;
