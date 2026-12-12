-- Module data dump: chat (from ishare_dev). Tables: chat_join_requests chat_member_proposals conversation_members conversations messages
-- Load with: sh source/docker/local-db/db.sh load chat [dev|stable]. Safe to repeat: existing rows are kept.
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
-- Data for Name: conversations; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.conversations (id, invite_link, is_approval_on, name, type) VALUES (1, NULL, NULL, NULL, 'DIRECT') ON CONFLICT DO NOTHING;
INSERT INTO public.conversations (id, invite_link, is_approval_on, name, type) VALUES (2, NULL, NULL, NULL, 'DIRECT') ON CONFLICT DO NOTHING;


--
-- Data for Name: chat_join_requests; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: chat_member_proposals; Type: TABLE DATA; Schema: public; Owner: -
--



--
-- Data for Name: messages; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.messages (id, content, is_recalled, sent_at, conversation_id, sender_id) VALUES (1, 'Chào thầy, em muốn hỏi cách làm câu 6 trong đề cương ạ.', false, '2026-12-12 14:51:32.915989+00', 1, 3) ON CONFLICT DO NOTHING;
INSERT INTO public.messages (id, content, is_recalled, sent_at, conversation_id, sender_id) VALUES (2, 'Chào Lan. Câu 6 dùng định lý ba đường vuông góc, em vẽ thêm đường cao từ S xuống mặt đáy nhé.', false, '2026-12-12 14:51:32.985316+00', 1, 1) ON CONFLICT DO NOTHING;
INSERT INTO public.messages (id, content, is_recalled, sent_at, conversation_id, sender_id) VALUES (3, 'Em cảm ơn thầy, em làm ra SH = a√2/2 ạ 😀', false, '2026-12-12 14:51:33.024144+00', 1, 3) ON CONFLICT DO NOTHING;
INSERT INTO public.messages (id, content, is_recalled, sent_at, conversation_id, sender_id) VALUES (4, 'Lan ơi, đề cương môn Lý có thêm chương nào không?', false, '2026-12-12 14:51:33.20077+00', 2, 4) ON CONFLICT DO NOTHING;
INSERT INTO public.messages (id, content, is_recalled, sent_at, conversation_id, sender_id) VALUES (5, 'Có thêm chương 5 nữa nhé, tối nay mình chụp ảnh gửi bạn.', false, '2026-12-12 14:51:33.274768+00', 2, 3) ON CONFLICT DO NOTHING;


--
-- Data for Name: conversation_members; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.conversation_members (id, left_at, role, status, conversation_id, last_read_message_id, user_id) VALUES (1, NULL, NULL, 'ACTIVE', 1, 3, 3) ON CONFLICT DO NOTHING;
INSERT INTO public.conversation_members (id, left_at, role, status, conversation_id, last_read_message_id, user_id) VALUES (2, NULL, NULL, 'ACTIVE', 1, 3, 1) ON CONFLICT DO NOTHING;
INSERT INTO public.conversation_members (id, left_at, role, status, conversation_id, last_read_message_id, user_id) VALUES (3, NULL, NULL, 'ACTIVE', 2, 4, 4) ON CONFLICT DO NOTHING;
INSERT INTO public.conversation_members (id, left_at, role, status, conversation_id, last_read_message_id, user_id) VALUES (4, NULL, NULL, 'ACTIVE', 2, 5, 3) ON CONFLICT DO NOTHING;


--
-- Name: chat_join_requests_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chat_join_requests_id_seq', 1, false);


--
-- Name: chat_member_proposals_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.chat_member_proposals_id_seq', 1, false);


--
-- Name: conversation_members_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.conversation_members_id_seq', 4, true);


--
-- Name: conversations_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.conversations_id_seq', 2, true);


--
-- Name: messages_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.messages_id_seq', 5, true);


--
-- PostgreSQL database dump complete
--



-- Move identity/serial counters past the loaded ids.
SELECT setval('public.chat_join_requests_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.chat_join_requests), (SELECT count(*) > 0 FROM public.chat_join_requests));
SELECT setval('public.chat_member_proposals_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.chat_member_proposals), (SELECT count(*) > 0 FROM public.chat_member_proposals));
SELECT setval('public.conversation_members_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.conversation_members), (SELECT count(*) > 0 FROM public.conversation_members));
SELECT setval('public.conversations_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.conversations), (SELECT count(*) > 0 FROM public.conversations));
SELECT setval('public.messages_id_seq', (SELECT COALESCE(MAX(id), 1) FROM public.messages), (SELECT count(*) > 0 FROM public.messages));
