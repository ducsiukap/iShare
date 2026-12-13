-- Module data dump: common (from ishare_dev). Tables: admin_logs config_switches moderation_logs
-- Load with: sh source/docker/local-db/db.sh load common [dev|stable]. Safe to repeat: existing rows are kept.
-- Needs the referenced rows of other modules (for example users) to exist already.
--
-- PostgreSQL database dump
--


-- Dumped from database version 17.12 (Debian 17.12-1.pgdg13+1)
-- Dumped by pg_dump version 17.12 (Debian 17.12-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Data for Name: config_switches; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.config_switches (id, name, status) VALUES (1, 'AI_ENABLED', 'ON') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (2, 'AI_SEARCH', 'ON') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (3, 'AI_MODERATION', 'ON') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (4, 'AI_TOPIC_SUGGESTION', 'ON') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (5, 'MAINTENANCE_MODE', 'OFF') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (6, 'REGISTRATION_PAUSED', 'OFF') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (7, 'GROUP_ENABLED', 'ON') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (8, 'CHAT_ENABLED', 'ON') ON CONFLICT DO NOTHING;
INSERT INTO public.config_switches (id, name, status) VALUES (9, 'GAMIFICATION_ENABLED', 'ON') ON CONFLICT DO NOTHING;


--
-- Data for Name: admin_logs; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.admin_logs (id, action_type, is_by_system, created_at, reason, actor_id, appeal_id, banner_id, comment_id, config_switch_id, group_id, post_id, report_case_id, tag_id, target_user_id, topic_id) VALUES (7, 'CONCLUDE_CASE', false, '2026-12-13 02:00:09.250115+00', 'Không đủ căn cứ vi phạm', 1, NULL, NULL, NULL, NULL, NULL, NULL, 7, NULL, 4, NULL) ON CONFLICT DO NOTHING;


--
-- Data for Name: moderation_logs; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.moderation_logs (id, action_type, is_by_ai, created_at, reason, actor_id, comment_id, group_id, post_id, report_case_id, tag_id, target_user_id) VALUES (18, 'CONCLUDE_CASE', false, '2026-12-13 02:00:09.247232+00', 'Không đủ căn cứ vi phạm', 1, NULL, NULL, NULL, 7, NULL, 4) ON CONFLICT DO NOTHING;


--
-- Name: admin_logs_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.admin_logs_id_seq', 7, true);


--
-- Name: config_switches_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.config_switches_id_seq', 9, true);


--
-- Name: moderation_logs_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.moderation_logs_id_seq', 18, true);


--
-- PostgreSQL database dump complete
--



-- Move identity/serial counters past the loaded ids.
SELECT setval('public.admin_logs_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.admin_logs), (SELECT count(*) > 0 FROM public.admin_logs));
SELECT setval('public.config_switches_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.config_switches), (SELECT count(*) > 0 FROM public.config_switches));
SELECT setval('public.moderation_logs_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.moderation_logs), (SELECT count(*) > 0 FROM public.moderation_logs));
