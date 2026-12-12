-- PostgreSQL sample data. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation, in the documented order. No existing rows are updated.
BEGIN;
-- Sample account sign-in guide (English).
-- Shared plaintext password for ALL 41 password-enabled accounts: UserDemo!2026
-- Sign in with the email below and that password, NOT the stored PBKDF2 hash.
-- Account email                  | Role / expected account state
-- minh_admin@example.com         | ADMIN; active, setup completed.
-- ha_mod@example.com             | MODERATOR; active, setup completed.
-- lan_12@example.com             | USER; active, setup completed.
-- binh_11@example.com            | USER; password enabled, also has a synthetic Google link.
-- mai_email@example.com          | USER; email verification still required.
-- tuan_setup@example.com         | USER; email verified, profile setup still required.
-- linh_policy@example.com        | USER; acceptance of the latest policy still required.
-- nam_banned@example.com         | USER; banned, subject to the ban access restrictions.
-- huy_return@example.com         | USER; deactivated 1 day before initial seed load.
-- trang_warning@example.com      | USER; deactivated 13 days before initial seed load.
-- khoa_overdue@example.com       | USER; deactivated 15 days before initial seed load.
-- Additional 30 regular member accounts are documented individually near the end of this file.
-- Deactivated accounts cannot use normal login; reactivation is subject to its deadline.
-- Exceptions WITHOUT a password:
-- an_google@example.com          | Google-only sample; password is NULL.
-- thao_deleted (username only)   | Deleted tombstone; email and password are NULL.
-- Google subjects are synthetic: neither Google link can authenticate with real Google.
-- Dates are relative to the first successful insert; account state can change afterwards.
-- Existing rows are NOT updated: reloading this file does not reset their passwords.
-- Accounts from other scripts/databases are not covered by this shared password.
-- Names/emails are fictional; do not deliver email to them.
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

-- Additional regular members: 30 ACTIVE / SETUP_COMPLETED USER accounts.
-- Ten members per grade (10, 11, 12). Login: <username>@example.com / UserDemo!2026.
-- Profiles and current sample policy consent are included; points start at zero.
-- No posts, group memberships, provider assets or live sessions are fabricated.
-- Nguyễn Đức Anh: grade 10; email duc_anh_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'duc_anh_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','duc_anh_10','Nguyễn Đức Anh','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '7 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='duc_anh_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='duc_anh_10@example.com'),NULL,'Thích hình học và tìm nhiều cách giải cho một bài toán.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='duc_anh_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='duc_anh_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='duc_anh_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Trần Bảo Ngọc: grade 10; email bao_ngoc_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'bao_ngoc_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','bao_ngoc_10','Trần Bảo Ngọc','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '18 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='bao_ngoc_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='bao_ngoc_10@example.com'),NULL,'Ghi chép kiến thức Ngữ văn bằng sơ đồ tư duy.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='bao_ngoc_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='bao_ngoc_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='bao_ngoc_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Lê Gia Huy: grade 10; email gia_huy_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'gia_huy_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','gia_huy_10','Lê Gia Huy','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '29 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='gia_huy_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='gia_huy_10@example.com'),NULL,'Đang học Python và luyện những bài lập trình đầu tiên.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='gia_huy_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='gia_huy_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='gia_huy_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Phạm Khánh Vy: grade 10; email khanh_vy_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'khanh_vy_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','khanh_vy_10','Phạm Khánh Vy','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '40 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='khanh_vy_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='khanh_vy_10@example.com'),NULL,'Luyện tiếng Anh mỗi ngày qua sách và hội thoại.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='khanh_vy_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='khanh_vy_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='khanh_vy_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Hoàng Minh Khang: grade 10; email minh_khang_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'minh_khang_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','minh_khang_10','Hoàng Minh Khang','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '51 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='minh_khang_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='minh_khang_10@example.com'),NULL,'Yêu thích thí nghiệm Vật lý và các ứng dụng trong đời sống.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='minh_khang_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='minh_khang_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='minh_khang_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Võ Thanh Trúc: grade 10; email thanh_truc_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'thanh_truc_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','thanh_truc_10','Võ Thanh Trúc','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '62 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='thanh_truc_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='thanh_truc_10@example.com'),NULL,'Cùng trao đổi cách học Hóa học dễ hiểu và dễ nhớ.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='thanh_truc_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='thanh_truc_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='thanh_truc_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Đặng Quốc Bảo: grade 10; email quoc_bao_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'quoc_bao_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','quoc_bao_10','Đặng Quốc Bảo','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '73 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='quoc_bao_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='quoc_bao_10@example.com'),NULL,'Quan tâm đến môi trường và kiến thức Sinh học.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='quoc_bao_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='quoc_bao_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='quoc_bao_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Bùi Ngọc Hân: grade 10; email ngoc_han_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'ngoc_han_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','ngoc_han_10','Bùi Ngọc Hân','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '84 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='ngoc_han_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='ngoc_han_10@example.com'),NULL,'Thích đọc sách lịch sử và chia sẻ ghi chú sau mỗi bài học.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='ngoc_han_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='ngoc_han_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='ngoc_han_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Đỗ Tiến Đạt: grade 10; email tien_dat_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'tien_dat_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','tien_dat_10','Đỗ Tiến Đạt','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '95 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='tien_dat_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='tien_dat_10@example.com'),NULL,'Tìm bạn cùng ôn Toán và trao đổi bài tập cuối tuần.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='tien_dat_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='tien_dat_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='tien_dat_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Hồ Phương Nhi: grade 10; email phuong_nhi_10@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'phuong_nhi_10@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','phuong_nhi_10','Hồ Phương Nhi','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '106 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='phuong_nhi_10@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='phuong_nhi_10@example.com'),NULL,'Học Địa lý qua bản đồ và những câu chuyện về các vùng miền.','GRADE_10'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='phuong_nhi_10@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='phuong_nhi_10@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='phuong_nhi_10@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Nguyễn Anh Tuấn: grade 11; email anh_tuan_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'anh_tuan_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','anh_tuan_11','Nguyễn Anh Tuấn','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '117 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='anh_tuan_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='anh_tuan_11@example.com'),NULL,'Luyện lượng giác và chia sẻ các lỗi thường gặp khi biến đổi.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='anh_tuan_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='anh_tuan_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='anh_tuan_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Trần Thu Uyên: grade 11; email thu_uyen_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'thu_uyen_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','thu_uyen_11','Trần Thu Uyên','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '128 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='thu_uyen_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='thu_uyen_11@example.com'),NULL,'Yêu văn học Việt Nam và thích trao đổi cảm nhận về tác phẩm.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='thu_uyen_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='thu_uyen_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='thu_uyen_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Lê Hoàng Nam: grade 11; email hoang_nam_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'hoang_nam_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','hoang_nam_11','Lê Hoàng Nam','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '139 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='hoang_nam_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='hoang_nam_11@example.com'),NULL,'Đang tìm hiểu thuật toán sắp xếp và cấu trúc dữ liệu cơ bản.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='hoang_nam_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='hoang_nam_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='hoang_nam_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Phạm Ngọc Diệp: grade 11; email ngoc_diep_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'ngoc_diep_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','ngoc_diep_11','Phạm Ngọc Diệp','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '150 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='ngoc_diep_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='ngoc_diep_11@example.com'),NULL,'Luyện phát âm tiếng Anh và học từ mới theo chủ đề.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='ngoc_diep_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='ngoc_diep_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='ngoc_diep_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Hoàng Bảo Long: grade 11; email bao_long_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'bao_long_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','bao_long_11','Hoàng Bảo Long','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '161 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='bao_long_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='bao_long_11@example.com'),NULL,'Thích giải bài tập điện học và tự làm mô hình mạch điện.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='bao_long_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='bao_long_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='bao_long_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Võ Thảo Nguyên: grade 11; email thao_nguyen_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'thao_nguyen_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','thao_nguyen_11','Võ Thảo Nguyên','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '172 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='thao_nguyen_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='thao_nguyen_11@example.com'),NULL,'Tổng hợp kiến thức Hóa hữu cơ bằng bảng so sánh.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='thao_nguyen_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='thao_nguyen_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='thao_nguyen_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Đặng Minh Trí: grade 11; email minh_tri_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'minh_tri_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','minh_tri_11','Đặng Minh Trí','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '183 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='minh_tri_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='minh_tri_11@example.com'),NULL,'Quan tâm đến di truyền học và các câu hỏi Sinh học thực tế.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='minh_tri_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='minh_tri_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='minh_tri_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Bùi Quỳnh Anh: grade 11; email quynh_anh_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'quynh_anh_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','quynh_anh_11','Bùi Quỳnh Anh','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '194 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='quynh_anh_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='quynh_anh_11@example.com'),NULL,'Ghi lại những mốc lịch sử qua dòng thời gian để dễ ôn tập.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='quynh_anh_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='quynh_anh_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='quynh_anh_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Đỗ Tuấn Kiệt: grade 11; email tuan_kiet_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'tuan_kiet_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','tuan_kiet_11','Đỗ Tuấn Kiệt','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '205 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='tuan_kiet_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='tuan_kiet_11@example.com'),NULL,'Cùng học hình học không gian và rèn cách trình bày lời giải.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='tuan_kiet_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='tuan_kiet_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='tuan_kiet_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Hồ Hải Yến: grade 11; email hai_yen_11@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'hai_yen_11@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','hai_yen_11','Hồ Hải Yến','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '216 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='hai_yen_11@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='hai_yen_11@example.com'),NULL,'Thích tìm hiểu kinh tế các vùng và kỹ năng đọc biểu đồ.','GRADE_11'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='hai_yen_11@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='hai_yen_11@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='hai_yen_11@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Nguyễn Nhật Minh: grade 12; email nhat_minh_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'nhat_minh_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','nhat_minh_12','Nguyễn Nhật Minh','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '17 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='nhat_minh_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='nhat_minh_12@example.com'),NULL,'Ôn giải tích theo từng chuyên đề và luyện đề tốt nghiệp.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='nhat_minh_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='nhat_minh_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='nhat_minh_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Trần Ngọc Linh: grade 12; email ngoc_linh_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'ngoc_linh_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','ngoc_linh_12','Trần Ngọc Linh','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '28 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='ngoc_linh_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='ngoc_linh_12@example.com'),NULL,'Luyện viết nghị luận xã hội với dẫn chứng từ đời sống.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='ngoc_linh_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='ngoc_linh_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='ngoc_linh_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Lê Quang Huy: grade 12; email quang_huy_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'quang_huy_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','quang_huy_12','Lê Quang Huy','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '39 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='quang_huy_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='quang_huy_12@example.com'),NULL,'Chuẩn bị cho ngành Công nghệ thông tin và luyện lập trình.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='quang_huy_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='quang_huy_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='quang_huy_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Phạm Khánh Linh: grade 12; email khanh_linh_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'khanh_linh_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','khanh_linh_12','Phạm Khánh Linh','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '50 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='khanh_linh_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='khanh_linh_12@example.com'),NULL,'Ôn tiếng Anh tốt nghiệp và rèn kỹ năng đọc hiểu.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='khanh_linh_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='khanh_linh_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='khanh_linh_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Hoàng Thanh Phong: grade 12; email thanh_phong_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'thanh_phong_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','thanh_phong_12','Hoàng Thanh Phong','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '61 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='thanh_phong_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='thanh_phong_12@example.com'),NULL,'Tổng hợp công thức dao động và sóng theo từng dạng bài.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='thanh_phong_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='thanh_phong_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='thanh_phong_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Võ Mỹ Duyên: grade 12; email my_duyen_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'my_duyen_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','my_duyen_12','Võ Mỹ Duyên','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '72 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='my_duyen_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='my_duyen_12@example.com'),NULL,'Luyện bài tập Hóa học và chia sẻ phương pháp cân bằng phản ứng.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='my_duyen_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='my_duyen_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='my_duyen_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Đặng Đức Hiếu: grade 12; email duc_hieu_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'duc_hieu_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','duc_hieu_12','Đặng Đức Hiếu','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '83 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='duc_hieu_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='duc_hieu_12@example.com'),NULL,'Ôn Sinh học theo sơ đồ và luyện phân tích bài tập di truyền.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='duc_hieu_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='duc_hieu_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='duc_hieu_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Bùi Phương Thảo: grade 12; email phuong_thao_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'phuong_thao_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','phuong_thao_12','Bùi Phương Thảo','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '94 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='phuong_thao_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='phuong_thao_12@example.com'),NULL,'Hệ thống kiến thức Lịch sử để chuẩn bị kỳ thi tốt nghiệp.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='phuong_thao_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='phuong_thao_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='phuong_thao_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Đỗ Bảo Khánh: grade 12; email bao_khanh_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'bao_khanh_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','bao_khanh_12','Đỗ Bảo Khánh','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '105 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='bao_khanh_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='bao_khanh_12@example.com'),NULL,'Cùng trao đổi đề Toán và lập kế hoạch ôn tập mỗi tuần.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='bao_khanh_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='bao_khanh_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='bao_khanh_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

-- Hồ Thùy Dương: grade 12; email thuy_duong_12@example.com; password UserDemo!2026.
INSERT INTO users (email,password,username,display_name,role,status,verification_level,google_link,deactivated_at,created_at,is_root,total_points)
SELECT 'thuy_duong_12@example.com','{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb','thuy_duong_12','Hồ Thùy Dương','USER','ACTIVE','SETUP_COMPLETED',NULL,NULL,CURRENT_TIMESTAMP - INTERVAL '116 days',false,0
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='thuy_duong_12@example.com');
INSERT INTO profiles (user_id,avatar,bio,grade_level)
SELECT (SELECT id FROM users WHERE email='thuy_duong_12@example.com'),NULL,'Rèn kỹ năng sử dụng Atlat và nhận xét bảng số liệu Địa lý.','GRADE_12'
WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id=(SELECT id FROM users WHERE email='thuy_duong_12@example.com'));
INSERT INTO policy_consents (user_id,policy_version_id,agreed_at)
SELECT (SELECT id FROM users WHERE email='thuy_duong_12@example.com'),(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1),CURRENT_TIMESTAMP - INTERVAL '1 hour'
WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id=(SELECT id FROM users WHERE email='thuy_duong_12@example.com') AND policy_version_id=(SELECT id FROM policy_versions WHERE version='2026.12' ORDER BY id DESC LIMIT 1));

COMMIT;
