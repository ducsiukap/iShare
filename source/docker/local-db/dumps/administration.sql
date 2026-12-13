-- Module data dump: administration (from ishare_dev). Tables: appeal_evidences appeals banner_dismissals banners bans proposals report_cases report_evidences reports warnings
-- Load with: sh source/docker/local-db/db.sh load administration [dev|stable]. Safe to repeat: existing rows are kept.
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
-- Data for Name: report_cases; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.report_cases (id, concluded_at, conclusion, conclusion_reason, is_ban_request, last_holder_action_at, opened_at, status, target_type, comment_id, concluded_by_id, group_id, holder_id, post_id, reported_user_id) VALUES (1, '2026-12-11 13:07:23.94825+00', NULL, 'Vi phạm quy tắc ứng xử nhiều lần.', true, NULL, '2026-12-10 13:07:23.94825+00', 'RESOLVED', 'USER', NULL, 2, NULL, NULL, NULL, 9) ON CONFLICT DO NOTHING;
INSERT INTO public.report_cases (id, concluded_at, conclusion, conclusion_reason, is_ban_request, last_holder_action_at, opened_at, status, target_type, comment_id, concluded_by_id, group_id, holder_id, post_id, reported_user_id) VALUES (7, '2026-12-13 02:00:09.247232+00', 'DISMISSED', 'Không đủ căn cứ vi phạm', false, NULL, '2026-12-13 02:00:09.170533+00', 'RESOLVED', 'USER', NULL, 1, NULL, NULL, NULL, 4) ON CONFLICT DO NOTHING;
INSERT INTO public.report_cases (id, concluded_at, conclusion, conclusion_reason, is_ban_request, last_holder_action_at, opened_at, status, target_type, comment_id, concluded_by_id, group_id, holder_id, post_id, reported_user_id) VALUES (8, NULL, NULL, NULL, false, NULL, '2026-12-13 02:00:09.270768+00', 'OPEN', 'USER', NULL, NULL, NULL, NULL, NULL, 4) ON CONFLICT DO NOTHING;
INSERT INTO public.report_cases (id, concluded_at, conclusion, conclusion_reason, is_ban_request, last_holder_action_at, opened_at, status, target_type, comment_id, concluded_by_id, group_id, holder_id, post_id, reported_user_id) VALUES (9, NULL, NULL, NULL, false, NULL, '2026-12-13 02:00:09.319164+00', 'OPEN', 'USER', NULL, NULL, NULL, NULL, NULL, 3) ON CONFLICT DO NOTHING;


--
-- Data for Name: bans; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.bans (id, duration, kind, reason, started_at, status, banned_by_id, banned_user_id, report_case_id) VALUES (1, 30, 'TEMPORARY', 'Tạm khóa do tiếp tục vi phạm quy tắc ứng xử.', '2026-12-11 13:07:23.94825+00', 'ACTIVE', 2, 9, 1) ON CONFLICT DO NOTHING;


--
-- Data for Name: warnings; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: appeals; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: appeal_evidences; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: banners; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: banner_dismissals; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: proposals; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: reports; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.reports (id, description, is_ai_created, reason, reported_at, scan_score, report_case_id, reporter_id) VALUES (7, NULL, false, 'SYSTEMATIC_HARASSMENT', '2026-12-13 02:00:09.170533+00', NULL, 7, 3) ON CONFLICT DO NOTHING;
INSERT INTO public.reports (id, description, is_ai_created, reason, reported_at, scan_score, report_case_id, reporter_id) VALUES (8, NULL, false, 'SYSTEMATIC_HARASSMENT', '2026-12-13 02:00:09.270768+00', NULL, 8, 3) ON CONFLICT DO NOTHING;
INSERT INTO public.reports (id, description, is_ai_created, reason, reported_at, scan_score, report_case_id, reporter_id) VALUES (9, 'Hay nhắn tin làm phiền', false, 'OTHER', '2026-12-13 02:00:09.319164+00', NULL, 9, 4) ON CONFLICT DO NOTHING;
INSERT INTO public.reports (id, description, is_ai_created, reason, reported_at, scan_score, report_case_id, reporter_id) VALUES (10, 'Gửi nội dung không phù hợp trong tin nhắn', false, 'OTHER', '2026-12-13 02:00:09.35645+00', NULL, 9, 1) ON CONFLICT DO NOTHING;


--
-- Data for Name: report_evidences; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Name: appeal_evidences_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.appeal_evidences_id_seq', 1, false);


--
-- Name: appeals_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.appeals_id_seq', 1, false);


--
-- Name: banner_dismissals_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.banner_dismissals_id_seq', 1, false);


--
-- Name: banners_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.banners_id_seq', 1, false);


--
-- Name: bans_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.bans_id_seq', 3, true);


--
-- Name: proposals_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.proposals_id_seq', 1, false);


--
-- Name: report_cases_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.report_cases_id_seq', 9, true);


--
-- Name: report_evidences_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.report_evidences_id_seq', 1, false);


--
-- Name: reports_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.reports_id_seq', 10, true);


--
-- Name: warnings_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.warnings_id_seq', 13, true);


--
-- PostgreSQL database dump complete
--



-- Move identity/serial counters past the loaded ids.
SELECT setval('public.appeal_evidences_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.appeal_evidences), (SELECT count(*) > 0 FROM public.appeal_evidences));
SELECT setval('public.appeals_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.appeals), (SELECT count(*) > 0 FROM public.appeals));
SELECT setval('public.banner_dismissals_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.banner_dismissals), (SELECT count(*) > 0 FROM public.banner_dismissals));
SELECT setval('public.banners_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.banners), (SELECT count(*) > 0 FROM public.banners));
SELECT setval('public.bans_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.bans), (SELECT count(*) > 0 FROM public.bans));
SELECT setval('public.proposals_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.proposals), (SELECT count(*) > 0 FROM public.proposals));
SELECT setval('public.report_cases_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.report_cases), (SELECT count(*) > 0 FROM public.report_cases));
SELECT setval('public.report_evidences_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.report_evidences), (SELECT count(*) > 0 FROM public.report_evidences));
SELECT setval('public.reports_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.reports), (SELECT count(*) > 0 FROM public.reports));
SELECT setval('public.warnings_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.warnings), (SELECT count(*) > 0 FROM public.warnings));
