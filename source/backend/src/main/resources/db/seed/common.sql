-- PostgreSQL sample data. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation, in the documented order. No existing rows are updated.
BEGIN;
INSERT INTO config_switches (name,status)
SELECT 'AI_ENABLED','ON'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='AI_ENABLED');
INSERT INTO config_switches (name,status)
SELECT 'AI_SEARCH','ON'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='AI_SEARCH');
INSERT INTO config_switches (name,status)
SELECT 'AI_MODERATION','ON'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='AI_MODERATION');
INSERT INTO config_switches (name,status)
SELECT 'AI_TOPIC_SUGGESTION','ON'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='AI_TOPIC_SUGGESTION');
INSERT INTO config_switches (name,status)
SELECT 'MAINTENANCE_MODE','OFF'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='MAINTENANCE_MODE');
INSERT INTO config_switches (name,status)
SELECT 'REGISTRATION_PAUSED','OFF'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='REGISTRATION_PAUSED');
INSERT INTO config_switches (name,status)
SELECT 'GROUP_ENABLED','ON'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='GROUP_ENABLED');
INSERT INTO config_switches (name,status)
SELECT 'CHAT_ENABLED','ON'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='CHAT_ENABLED');
INSERT INTO config_switches (name,status)
SELECT 'GAMIFICATION_ENABLED','ON'
WHERE NOT EXISTS (SELECT 1 FROM config_switches WHERE name='GAMIFICATION_ENABLED');

COMMIT;
