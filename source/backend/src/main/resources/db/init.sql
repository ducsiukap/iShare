-- Language: English. PostgreSQL DEMO / LOCAL ACCEPTANCE DATA ONLY.
-- Prerequisite: create the current application schema (68 tables) before loading.
-- From source/backend: psql -v ON_ERROR_STOP=1 -d <database> -f src/main/resources/db/init.sql
-- To target another schema, SET search_path TO that_schema, public before running.
-- This file is manual: it is not enabled as an automatic Spring startup initializer.
--
-- Password for all password-enabled demo accounts: UserDemo!2026
-- Emails: demo.member@example.test, demo.moderator@example.test,
-- demo.admin@example.test, demo.verify@example.test, demo.setup@example.test,
-- demo.policy@example.test, demo.banned@example.test, demo.reactivate@example.test,
-- demo.warning@example.test, demo.purge@example.test.
-- demo.google@example.test is a SYNTHETIC Google-only identity (no password).
-- demo_deleted is an anonymized tombstone (no email/password).
-- No application/provider credentials, existing sessions or refresh tokens are exported.
-- Sign in normally to create sessions bound to the receiving application's JWT key.
-- Existing rows/settings are not reset; rerunning does not duplicate this seed.
-- Reserved demo identity collisions abort the entire transaction instead of overwriting.
-- Keep lifecycle/mail jobs disabled during manual inspection: warning/purge fixtures
-- deliberately have old deactivation dates. Use only an isolated development environment.
--
-- Demo verify-email proof (test-only; usable once within one hour of initial load):
-- leIpEjnNyzBOTDkbHPaSgzUBPfwfgVHDTmP89xo2W4o
-- Only its SHA-256 hash is stored in magic_links; addresses do not receive real mail.

BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';
SELECT pg_advisory_xact_lock(hashtext('ishare-demo-user-seed-v1'));

DO $seed$
DECLARE
    v_now timestamptz := date_trunc('second', CURRENT_TIMESTAMP);
    v_password text := '{pbkdf2@SpringSecurity_v5_8}184f1bd43997aebb11585d45b696e71cda5b69c8d20c8d5acf08de6c6cbc5a759a86b837050f948d97c9e9b500f42bbb';
    v_users jsonb := '{}'::jsonb;
    v_policy bigint;
    v_id bigint;
    v_member bigint;
    v_admin bigint;
    v_banned bigint;
    v_group bigint;
    v_badge bigint;
    v_report bigint;
    v_ban bigint;
    v_ban_started timestamptz;
    v_email text;
    v_username text;
    v_old_email text;
    v_old_username text;
    v_table text;
    r record;
BEGIN
    FOREACH v_table IN ARRAY ARRAY['users','profiles','policy_versions','policy_consents',
        'config_switches','groups','group_members','follows','badges','earned_badges',
        'report_cases','bans','user_warning_statuses','magic_links']
    LOOP
        IF NOT EXISTS (SELECT 1 FROM information_schema.tables
                       WHERE table_schema = current_schema() AND table_name = v_table) THEN
            RAISE EXCEPTION 'Missing table %.%. Initialize the application schema first.', current_schema(), v_table;
        END IF;
    END LOOP;

    INSERT INTO config_switches(name,status)
    SELECT name, CASE WHEN name IN ('MAINTENANCE_MODE','REGISTRATION_PAUSED') THEN 'OFF' ELSE 'ON' END
    FROM unnest(ARRAY['AI_ENABLED','AI_SEARCH','AI_MODERATION','AI_TOPIC_SUGGESTION',
        'MAINTENANCE_MODE','REGISTRATION_PAUSED','GROUP_ENABLED','CHAT_ENABLED','GAMIFICATION_ENABLED']) AS names(name)
    ON CONFLICT (name) DO NOTHING;

    -- Reuse current policy: do not publish a new version invalidating existing users' consent.
    SELECT id INTO v_policy FROM policy_versions WHERE released_at <= v_now
    ORDER BY released_at DESC, id DESC LIMIT 1;
    IF v_policy IS NULL THEN
        INSERT INTO policy_versions(version,content,released_at)
        VALUES ('DEMO-USER-ACCEPTANCE-V1',
            'Local acceptance data only. This text is not production legal terms.', v_now - INTERVAL '1 minute')
        RETURNING id INTO v_policy;
    END IF;

    FOR r IN SELECT * FROM (VALUES
        ('member',    'USER',      'ACTIVE',      'SETUP_COMPLETED', true,  false, 0),
        ('moderator', 'MODERATOR', 'ACTIVE',      'SETUP_COMPLETED', true,  false, 0),
        ('admin',     'ADMIN',     'ACTIVE',      'SETUP_COMPLETED', true,  false, 0),
        ('verify',    'USER',      'ACTIVE',      'NONE',            true,  false, 0),
        ('setup',     'USER',      'ACTIVE',      'EMAIL_VERIFIED',  true,  false, 0),
        ('policy',    'USER',      'ACTIVE',      'SETUP_COMPLETED', false, false, 0),
        ('banned',    'USER',      'BANNED',      'SETUP_COMPLETED', true,  false, 0),
        ('reactivate','USER',      'DEACTIVATED', 'SETUP_COMPLETED', true,  false, 1),
        ('warning',   'USER',      'DEACTIVATED', 'SETUP_COMPLETED', true,  false, 13),
        ('purge',     'USER',      'DEACTIVATED', 'SETUP_COMPLETED', true,  false, 15),
        ('deleted',   'USER',      'DELETED',     'SETUP_COMPLETED', false, false, 0),
        ('google',    'USER',      'ACTIVE',      'SETUP_COMPLETED', true,  true,  0)
    ) AS fixtures(key,role,status,verification,consented,google_only,inactive_days)
    LOOP
        v_email := CASE WHEN r.status = 'DELETED' THEN NULL ELSE 'demo.' || r.key || '@example.test' END;
        v_username := CASE WHEN r.verification = 'SETUP_COMPLETED' THEN 'demo_' || r.key ELSE NULL END;
        SELECT id,email,username INTO v_id,v_old_email,v_old_username FROM users
        WHERE (v_email IS NOT NULL AND lower(email) = lower(v_email))
           OR (v_username IS NOT NULL AND lower(username) = lower(v_username));
        IF FOUND THEN
            IF v_old_email IS DISTINCT FROM v_email OR v_old_username IS DISTINCT FROM v_username THEN
                RAISE EXCEPTION 'Reserved demo identity collision for %. No records changed.', r.key;
            END IF;
        ELSE
            INSERT INTO users(email,password,username,display_name,role,status,verification_level,
                              google_link,deactivated_at,created_at,is_root,total_points)
            VALUES (v_email, CASE WHEN r.google_only OR r.status = 'DELETED' THEN NULL ELSE v_password END,
                    v_username, CASE WHEN r.status = 'DELETED' THEN NULL ELSE 'Demo ' || r.key END,
                    r.role,r.status,r.verification,
                    CASE WHEN r.google_only THEN 'demo-synthetic-google-sub-v1' ELSE NULL END,
                    CASE WHEN r.inactive_days > 0 THEN v_now - make_interval(days => r.inactive_days) ELSE NULL END,
                    v_now - INTERVAL '30 days',false,0)
            RETURNING id INTO v_id;
        END IF;
        v_users := v_users || jsonb_build_object(r.key,v_id);

        IF r.verification = 'SETUP_COMPLETED' AND r.status <> 'DELETED' THEN
            INSERT INTO profiles(user_id,avatar,bio,grade_level)
            SELECT v_id,NULL,'Demo acceptance fixture: ' || r.key,'GRADE_11'
            WHERE NOT EXISTS (SELECT 1 FROM profiles WHERE user_id = v_id);
        END IF;
        IF r.consented THEN
            INSERT INTO policy_consents(user_id,policy_version_id,agreed_at)
            SELECT v_id,v_policy,v_now
            WHERE NOT EXISTS (SELECT 1 FROM policy_consents WHERE user_id = v_id AND policy_version_id = v_policy);
        END IF;
    END LOOP;

    v_member := (v_users->>'member')::bigint;
    v_admin := (v_users->>'admin')::bigint;
    v_banned := (v_users->>'banned')::bigint;

    SELECT id INTO v_group FROM groups WHERE invite_link = '9292f23a-4f83-4ee0-af66-67a365d32f02';
    IF FOUND THEN
        IF NOT EXISTS (SELECT 1 FROM groups WHERE id = v_group AND creator_id = v_member) THEN
            RAISE EXCEPTION 'Reserved demo group identity collision.';
        END IF;
    ELSE
        INSERT INTO groups(name,description,privacy,is_pre_approval_on,is_anonymous_on,created_at,
                           is_deleted,mod_state,invite_link,creator_id)
        VALUES ('Demo User Acceptance Group','Local test fixture','PRIVATE',false,false,v_now,
                false,'NORMAL','9292f23a-4f83-4ee0-af66-67a365d32f02',v_member)
        RETURNING id INTO v_group;
    END IF;
    INSERT INTO group_members(group_id,user_id,role,joined_at,mod_appointed_at)
    SELECT v_group,v_member,'OWNER',v_now - INTERVAL '2 minutes',NULL
    WHERE NOT EXISTS (SELECT 1 FROM group_members WHERE group_id = v_group AND user_id = v_member);
    INSERT INTO group_members(group_id,user_id,role,joined_at,mod_appointed_at)
    SELECT v_group,(v_users->>'moderator')::bigint,'GROUP_MOD',v_now - INTERVAL '1 minute',v_now
    WHERE NOT EXISTS (SELECT 1 FROM group_members WHERE group_id = v_group AND user_id = (v_users->>'moderator')::bigint);

    INSERT INTO follows(followed_at,follower_id,followed_user_id)
    SELECT v_now,v_member,v_admin
    WHERE NOT EXISTS (SELECT 1 FROM follows WHERE follower_id = v_member AND followed_user_id = v_admin);

    SELECT id INTO v_badge FROM badges WHERE name = 'Demo User acceptance badge v1';
    IF NOT FOUND THEN
        INSERT INTO badges(name,threshold) VALUES ('Demo User acceptance badge v1',10) RETURNING id INTO v_badge;
    END IF;
    INSERT INTO earned_badges(achieved_at,user_id,badge_id)
    SELECT v_now,v_member,v_badge
    WHERE NOT EXISTS (SELECT 1 FROM earned_badges WHERE user_id = v_member AND badge_id = v_badge);

    SELECT id INTO v_report FROM report_cases
    WHERE reported_user_id = v_banned AND conclusion_reason = 'Demo User acceptance ban v1';
    IF NOT FOUND THEN
        INSERT INTO report_cases(target_type,status,opened_at,is_ban_request,reported_user_id,
                                 conclusion_reason,concluded_at,concluded_by_id)
        VALUES ('USER','RESOLVED',v_now,true,v_banned,'Demo User acceptance ban v1',v_now,v_admin)
        RETURNING id INTO v_report;
    END IF;
    SELECT id,started_at INTO v_ban,v_ban_started FROM bans
    WHERE report_case_id = v_report AND banned_user_id = v_banned;
    IF NOT FOUND THEN
        INSERT INTO bans(kind,duration,started_at,reason,status,report_case_id,banned_user_id,banned_by_id)
        VALUES ('TEMPORARY',30,v_now,'Demo acceptance fixture only','ACTIVE',v_report,v_banned,v_admin)
        RETURNING id,started_at INTO v_ban,v_ban_started;
    END IF;
    INSERT INTO user_warning_statuses(user_id,warning_count,ban_ends_at)
    SELECT v_banned,0,v_ban_started + INTERVAL '30 days'
    WHERE NOT EXISTS (SELECT 1 FROM user_warning_statuses WHERE user_id = v_banned);

    INSERT INTO magic_links(user_id,purpose,token,sent_at,is_used)
    SELECT (v_users->>'verify')::bigint,'EMAIL_VERIFICATION','afa15d44458c40b950fdce6c335f445ccd960fb55e1079309b344f7fb1a5d944',v_now,false
    WHERE NOT EXISTS (SELECT 1 FROM magic_links WHERE user_id = (v_users->>'verify')::bigint AND purpose = 'EMAIL_VERIFICATION');
    RAISE NOTICE 'Demo User seed ready: 12 accounts; existing records and active sessions preserved.';
END
$seed$;

COMMIT;
