-- PostgreSQL sample data for post module. Language: English SQL; Vietnamese names/content.
-- Run manually after schema creation and after user.sql + group.sql. No existing rows are updated.
BEGIN;

-- 1. Posts (8 realistic educational posts across lifecycle, moderation, lock, group, and word-count states)
INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Khi giải phương trình bậc hai ax^2 + bx + c = 0 có chứa tham số m, học sinh lớp 10 thường gặp ba dạng chính: tìm m để phương trình có nghiệm, tìm m để phương trình có hai nghiệm phân biệt cùng dấu hoặc trái dấu, và tìm m để hai nghiệm thỏa mãn hệ thức đối xứng theo định lý Vi-ét. Trước hết cần kiểm tra trường hợp hệ số a = 0 để tránh bỏ sót nghiệm bậc nhất. Sau đó mới tính biệt thức delta hoặc delta phẩy khi hệ số b chẵn để rút gọn biểu thức. Với các bài toán có điều kiện phụ như hai nghiệm dương, ta cần kết hợp đồng thời điều kiện delta không âm, tổng hai nghiệm dương và tích hai nghiệm dương. Nếu đề bài yêu cầu biểu thức không đối xứng giữa x1 và x2, có thể sử dụng phương pháp thế từ hệ thức Vi-ét kết hợp với phương trình ban đầu để khử biến. Cuối cùng luôn thử lại giá trị m vừa tìm được vào phương trình gốc để loại nghiệm ngoại lai. Ngoài ra khi làm bài trắc nghiệm dưới áp lực thời gian, các bạn nên kiểm tra nhanh các giá trị biên như m = 0, m = 1 hoặc m = -1 để loại trừ phương án nhiễu trước khi giải tự luận chi tiết. Mình đã tổng hợp thêm bảng xét dấu và các ví dụ minh họa từng bước từ cơ bản đến nâng cao để các bạn dễ ôn tập trước kỳ kiểm tra giữa học kỳ một. Nếu bạn nào có cách biến đổi nhanh hơn cho dạng căn thức hoặc trị tuyệt đối chứa tham số thì hãy bình luận bên dưới để mọi người cùng thảo luận và hoàn thiện tài liệu ôn thi chung của lớp."}]},{"type":"paragraph","content":[{"type":"text","text":"Chúc các bạn ôn tập hiệu quả và đạt điểm cao trong kỳ thi sắp tới! Hãy chia sẻ thêm các dạng bài tập hay mà bạn gặp trong đề cương ôn tập học kỳ để cùng nhau giải đáp chi tiết hơn nhé."}]}]}',
	'GRADE_10',
	CURRENT_TIMESTAMP - INTERVAL '14 days',
	CURRENT_TIMESTAMP - INTERVAL '12 days',
	'PUBLISHED', 'NORMAL', 'NONE', NULL,
	CURRENT_TIMESTAMP - INTERVAL '14 days',
	NULL, NULL, false, false,
	NULL, NULL, false, NULL, false, 0.04,
	false, NULL, false, false, NULL,
	NULL, false, 2, 2, 2,
	1, 1,
	(SELECT id FROM users WHERE username = 'lan_12'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'
);

INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Mẹo nhớ nhanh công thức tích phân từng phần môn Toán 12',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Quy tắc Nhất lô, nhì đa, tam lượng, tứ mũ giúp chọn u và dv chính xác khi giải tích phân từng phần. Nhờ @binh_11 kiểm tra giúp mình ví dụ câu 3 nhé!"}]}]}',
	'GRADE_12',
	CURRENT_TIMESTAMP - INTERVAL '10 days',
	CURRENT_TIMESTAMP - INTERVAL '9 days',
	'PUBLISHED', 'NORMAL', 'NONE', NULL,
	CURRENT_TIMESTAMP - INTERVAL '10 days',
	NULL, NULL, false, false,
	NULL, NULL, false, NULL, false, 0.02,
	false, NULL, false, false, NULL,
	NULL, true, 1, 1, NULL,
	1, 1,
	(SELECT id FROM users WHERE username = 'lan_12'),
	(SELECT id FROM groups WHERE invite_link = 'sample-toan12-2026'),
	NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Mẹo nhớ nhanh công thức tích phân từng phần môn Toán 12'
);

INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Phân tích dao động điều hòa và con lắc lò xo Vật lý 11',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Bài viết tổng hợp các công thức độc lập thời gian giữa li độ, vận tốc và gia tốc kèm bài tập tự luyện có đáp án."}]}]}',
	'GRADE_11',
	CURRENT_TIMESTAMP - INTERVAL '8 days',
	CURRENT_TIMESTAMP - INTERVAL '8 days',
	'PUBLISHED', 'NORMAL', 'COMMENT_LOCKED', 'AUTHOR',
	CURRENT_TIMESTAMP - INTERVAL '8 days',
	NULL, NULL, false, false,
	NULL, NULL, false, NULL, false, 0.03,
	false, NULL, false, false, NULL,
	NULL, true, 1, 1, NULL,
	1, 1,
	(SELECT id FROM users WHERE username = 'binh_11'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Phân tích dao động điều hòa và con lắc lò xo Vật lý 11'
);

INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Nháp: Ghi chú ôn tập Hóa hữu cơ este - lipit',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Đang tổng hợp phản ứng xà phòng hóa và bài toán đốt cháy este no đơn chức mạch hở."}]}]}',
	'GRADE_12',
	CURRENT_TIMESTAMP - INTERVAL '5 days',
	CURRENT_TIMESTAMP - INTERVAL '4 days',
	'DRAFT', 'NORMAL', 'NONE', NULL,
	NULL,
	NULL, NULL, false, false,
	NULL, NULL, false, NULL, false, NULL,
	false, NULL, false, false, NULL,
	NULL, false, 1, 1, NULL,
	1, 1,
	(SELECT id FROM users WHERE username = 'binh_11'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Nháp: Ghi chú ôn tập Hóa hữu cơ este - lipit'
);

INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Bài viết chờ duyệt: Đề cương ôn tập Tiếng Anh giữa kỳ',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Tổng hợp ngữ pháp câu điều kiện loại 1, 2, 3 và mệnh đề quan hệ rút gọn."}]}]}',
	'GRADE_11',
	CURRENT_TIMESTAMP - INTERVAL '3 days',
	CURRENT_TIMESTAMP - INTERVAL '3 days',
	'PENDING', 'NORMAL', 'NONE', NULL,
	NULL,
	NULL, NULL, true, false,
	NULL, NULL, false, NULL, false, 0.21,
	false, NULL, false, false, NULL,
	NULL, false, 1, 1, NULL,
	1, 1,
	(SELECT id FROM users WHERE username = 'linh_policy'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Bài viết chờ duyệt: Đề cương ôn tập Tiếng Anh giữa kỳ'
);

INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Bài viết bị từ chối: Chia sẻ link tải tài liệu ngoài nguồn kiểm duyệt',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Nội dung chứa liên kết rút gọn chưa được xác thực nguồn học liệu."}]}]}',
	'GRADE_10',
	CURRENT_TIMESTAMP - INTERVAL '7 days',
	CURRENT_TIMESTAMP - INTERVAL '6 days',
	'REJECTED', 'NORMAL', 'NONE', NULL,
	NULL,
	'Liên kết ngoài chưa rõ nguồn gốc vi phạm quy định cộng đồng.', 'SPAM', false, false,
	NULL, NULL, false, CURRENT_TIMESTAMP - INTERVAL '6 days', false, 0.89,
	false, NULL, false, false, NULL,
	NULL, false, 1, 1, NULL,
	1, 1,
	(SELECT id FROM users WHERE username = 'binh_11'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Bài viết bị từ chối: Chia sẻ link tải tài liệu ngoài nguồn kiểm duyệt'
);

INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Kinh nghiệm lập trình quy hoạch động cơ bản cho kỳ thi Tin học',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Bắt đầu từ bài toán cái túi 0-1 và dãy con tăng dài nhất để nắm vững cách dựng trạng thái."}]}]}',
	'GRADE_11',
	CURRENT_TIMESTAMP - INTERVAL '6 days',
	CURRENT_TIMESTAMP - INTERVAL '5 days',
	'HIDDEN', 'NORMAL', 'NONE', NULL,
	CURRENT_TIMESTAMP - INTERVAL '6 days',
	NULL, NULL, false, false,
	NULL, NULL, false, NULL, false, 0.01,
	false, NULL, false, false, NULL,
	NULL, false, 1, 1, NULL,
	1, 1,
	(SELECT id FROM users WHERE username = 'ha_mod'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Kinh nghiệm lập trình quy hoạch động cơ bản cho kỳ thi Tin học'
);

INSERT INTO posts (
	title, content, grade_level, created_at, updated_at, publish_state, mod_state, lock_level, locked_by,
	published_at, rejection_reason, violation_category, is_in_review_queue, is_edited_while_hidden,
	deleted_at, publish_state_before_delete, is_permanently_deleted, rejected_at, is_anonymous, scan_score,
	is_awaiting_group_review, last_holder_action_at, is_removed_from_group, is_points_deducted, deducted_points,
	embedding, needs_embedding, text_version, scan_version, embedding_text_version,
	group_review_version, group_hold_version, author_id, group_id, group_holder_id
)
SELECT
	'Bài viết đã xóa tạm: Ghi chú ôn tập Ngữ văn 12',
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Ghi chú nháp cũ đã được chuyển vào thùng rác để dọn dẹp hồ sơ."}]}]}',
	'GRADE_12',
	CURRENT_TIMESTAMP - INTERVAL '20 days',
	CURRENT_TIMESTAMP - INTERVAL '2 days',
	'DELETED', 'NORMAL', 'NONE', NULL,
	CURRENT_TIMESTAMP - INTERVAL '20 days',
	NULL, NULL, false, false,
	CURRENT_TIMESTAMP - INTERVAL '2 days', 'PUBLISHED', false, NULL, false, 0.01,
	false, NULL, false, false, NULL,
	NULL, false, 1, 1, NULL,
	1, 1,
	(SELECT id FROM users WHERE username = 'lan_12'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM posts WHERE title = 'Bài viết đã xóa tạm: Ghi chú ôn tập Ngữ văn 12'
);

-- 2. Post Revisions (edit history on post #1)
INSERT INTO post_revisions (content, title, edited_at, post_id)
SELECT
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Bản đầu tiên tóm tắt điều kiện delta và hệ thức Vi-ét cho phương trình bậc hai."}]}]}',
	'Phương pháp giải phương trình bậc hai chứa tham số m (Bản 1)',
	CURRENT_TIMESTAMP - INTERVAL '13 days',
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
WHERE NOT EXISTS (
	SELECT 1 FROM post_revisions
	WHERE post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
	  AND title = 'Phương pháp giải phương trình bậc hai chứa tham số m (Bản 1)'
);

-- 3. Post Attachments & Temp Attachments
INSERT INTO post_attachments (kind, file_format, file_size, file_url, file_name, public_id, resource_type, post_id)
SELECT
	'DOCUMENT', 'PDF', 1248576,
	'https://res.cloudinary.com/ishare-demo/raw/upload/v1700000001/de-cuong-phuong-trinh-bac-hai.pdf',
	'de-cuong-phuong-trinh-bac-hai.pdf', 'ishare/posts/de-cuong-phuong-trinh-bac-hai', 'raw',
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
WHERE NOT EXISTS (
	SELECT 1 FROM post_attachments WHERE file_name = 'de-cuong-phuong-trinh-bac-hai.pdf'
);

INSERT INTO post_attachments (kind, file_format, file_size, file_url, file_name, public_id, resource_type, post_id)
SELECT
	'IMAGE', 'PNG', 342180,
	'https://res.cloudinary.com/ishare-demo/image/upload/v1700000002/bang-xet-dau-delta.png',
	'bang-xet-dau-delta.png', 'ishare/posts/bang-xet-dau-delta', 'image',
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
WHERE NOT EXISTS (
	SELECT 1 FROM post_attachments WHERE file_name = 'bang-xet-dau-delta.png'
);

INSERT INTO temp_attachments (uploader_id, kind, file_format, file_size, file_url, file_name, public_id, resource_type, created_at, claimed_post_id)
SELECT
	(SELECT id FROM users WHERE username = 'lan_12'),
	'IMAGE', 'PNG', 342180,
	'https://res.cloudinary.com/ishare-demo/image/upload/v1700000002/bang-xet-dau-delta.png',
	'bang-xet-dau-delta.png', 'ishare/temp/bang-xet-dau-delta', 'image',
	CURRENT_TIMESTAMP - INTERVAL '14 days',
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
WHERE NOT EXISTS (
	SELECT 1 FROM temp_attachments WHERE public_id = 'ishare/temp/bang-xet-dau-delta'
);

-- 4. Polls, Poll Options & Poll Selections
INSERT INTO polls (allow_multiple, show_result_before_vote, expires_at, is_closed, post_id)
SELECT
	false, true, CURRENT_TIMESTAMP + INTERVAL '7 days', false,
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
WHERE NOT EXISTS (
	SELECT 1 FROM polls WHERE post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
);

INSERT INTO poll_options (label, poll_id)
SELECT 'Dùng biệt thức delta thu gọn', p.id
FROM polls p
WHERE p.post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
  AND NOT EXISTS (SELECT 1 FROM poll_options o WHERE o.poll_id = p.id AND o.label = 'Dùng biệt thức delta thu gọn');

INSERT INTO poll_options (label, poll_id)
SELECT 'Phân tích nhân tử trực tiếp', p.id
FROM polls p
WHERE p.post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
  AND NOT EXISTS (SELECT 1 FROM poll_options o WHERE o.poll_id = p.id AND o.label = 'Phân tích nhân tử trực tiếp');

INSERT INTO poll_options (label, poll_id)
SELECT 'Kết hợp hệ thức Vi-ét và đồ thị', p.id
FROM polls p
WHERE p.post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
  AND NOT EXISTS (SELECT 1 FROM poll_options o WHERE o.poll_id = p.id AND o.label = 'Kết hợp hệ thức Vi-ét và đồ thị');

INSERT INTO poll_selections (poll_option_id, voter_id)
SELECT
	(SELECT o.id FROM poll_options o JOIN polls p ON o.poll_id = p.id
	 WHERE p.post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
	   AND o.label = 'Dùng biệt thức delta thu gọn'),
	(SELECT id FROM users WHERE username = 'binh_11')
WHERE NOT EXISTS (
	SELECT 1 FROM poll_selections ps
	JOIN poll_options o ON ps.poll_option_id = o.id
	WHERE o.label = 'Dùng biệt thức delta thu gọn'
	  AND ps.voter_id = (SELECT id FROM users WHERE username = 'binh_11')
);

-- 5. Comments (root comments + 2-level reply + soft-deleted parent preserving reply)
INSERT INTO comments (content, published_at, edited_at, mod_state, deleted_at, scanned_at, is_removed_from_group, is_points_deducted, post_id, author_id, parent_comment_id, replied_to_id)
SELECT
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Cảm ơn bạn đã tổng hợp rất chi tiết phần xét a = 0, trước mình hay quên trường hợp này khi làm trắc nghiệm."}]}]}',
	CURRENT_TIMESTAMP - INTERVAL '13 days', NULL, 'NORMAL', NULL, CURRENT_TIMESTAMP - INTERVAL '13 days', false, false,
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	(SELECT id FROM users WHERE username = 'binh_11'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM comments WHERE content LIKE '%hay quên trường hợp này khi làm trắc nghiệm%'
);

INSERT INTO comments (content, published_at, edited_at, mod_state, deleted_at, scanned_at, is_removed_from_group, is_points_deducted, post_id, author_id, parent_comment_id, replied_to_id)
SELECT
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Đúng rồi @binh_11, dạng chứa tham số ở hệ số x^2 rất hay có bẫy ở trường hợp suy biến bậc nhất."}]}]}',
	CURRENT_TIMESTAMP - INTERVAL '12 days', NULL, 'NORMAL', NULL, CURRENT_TIMESTAMP - INTERVAL '12 days', false, false,
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	(SELECT id FROM users WHERE username = 'lan_12'),
	(SELECT id FROM comments WHERE content LIKE '%hay quên trường hợp này khi làm trắc nghiệm%' LIMIT 1),
	(SELECT id FROM comments WHERE content LIKE '%hay quên trường hợp này khi làm trắc nghiệm%' LIMIT 1)
WHERE NOT EXISTS (
	SELECT 1 FROM comments WHERE content LIKE '%trường hợp suy biến bậc nhất%'
);

INSERT INTO comments (content, published_at, edited_at, mod_state, deleted_at, scanned_at, is_removed_from_group, is_points_deducted, post_id, author_id, parent_comment_id, replied_to_id)
SELECT
	'{"version":1,"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"Mình đã kiểm tra câu 3 trong nhóm rồi, kết quả ra e^x(x - 1) + C là chính xác nhé."}]}]}',
	CURRENT_TIMESTAMP - INTERVAL '9 days', NULL, 'NORMAL', NULL, CURRENT_TIMESTAMP - INTERVAL '9 days', false, false,
	(SELECT id FROM posts WHERE title = 'Mẹo nhớ nhanh công thức tích phân từng phần môn Toán 12'),
	(SELECT id FROM users WHERE username = 'binh_11'),
	NULL, NULL
WHERE NOT EXISTS (
	SELECT 1 FROM comments WHERE content LIKE '%kết quả ra e^x%'
);

-- 6. Upvotes & Upvote Changes
INSERT INTO upvotes (upvoted_at, upvoter_id, post_id, comment_id)
SELECT
	CURRENT_TIMESTAMP - INTERVAL '13 days',
	(SELECT id FROM users WHERE username = 'binh_11'),
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	NULL
WHERE NOT EXISTS (
	SELECT 1 FROM upvotes
	WHERE upvoter_id = (SELECT id FROM users WHERE username = 'binh_11')
	  AND post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
);

INSERT INTO upvotes (upvoted_at, upvoter_id, post_id, comment_id)
SELECT
	CURRENT_TIMESTAMP - INTERVAL '12 days',
	(SELECT id FROM users WHERE username = 'ha_mod'),
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	NULL
WHERE NOT EXISTS (
	SELECT 1 FROM upvotes
	WHERE upvoter_id = (SELECT id FROM users WHERE username = 'ha_mod')
	  AND post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
);

INSERT INTO upvotes (upvoted_at, upvoter_id, post_id, comment_id)
SELECT
	CURRENT_TIMESTAMP - INTERVAL '12 days',
	(SELECT id FROM users WHERE username = 'lan_12'),
	NULL,
	(SELECT id FROM comments WHERE content LIKE '%hay quên trường hợp này khi làm trắc nghiệm%' LIMIT 1)
WHERE NOT EXISTS (
	SELECT 1 FROM upvotes
	WHERE upvoter_id = (SELECT id FROM users WHERE username = 'lan_12')
	  AND comment_id = (SELECT id FROM comments WHERE content LIKE '%hay quên trường hợp này khi làm trắc nghiệm%' LIMIT 1)
);

INSERT INTO upvote_changes (change_id, target_type, target_id, giver_id, recipient_id, operation, effective_at, applied_point_delta)
SELECT
	'seed-upvote-chg-001', 'POST',
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	(SELECT id FROM users WHERE username = 'binh_11'),
	(SELECT id FROM users WHERE username = 'lan_12'),
	'ADD', CURRENT_TIMESTAMP - INTERVAL '13 days', 2
WHERE NOT EXISTS (SELECT 1 FROM upvote_changes WHERE change_id = 'seed-upvote-chg-001');

INSERT INTO upvote_changes (change_id, target_type, target_id, giver_id, recipient_id, operation, effective_at, applied_point_delta)
SELECT
	'seed-upvote-chg-002', 'POST',
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	(SELECT id FROM users WHERE username = 'ha_mod'),
	(SELECT id FROM users WHERE username = 'lan_12'),
	'ADD', CURRENT_TIMESTAMP - INTERVAL '12 days', 2
WHERE NOT EXISTS (SELECT 1 FROM upvote_changes WHERE change_id = 'seed-upvote-chg-002');

-- 7. Mentions
INSERT INTO mentions (notified_at, mentioned_user_id, post_id, comment_id)
SELECT
	CURRENT_TIMESTAMP - INTERVAL '10 days',
	(SELECT id FROM users WHERE username = 'binh_11'),
	(SELECT id FROM posts WHERE title = 'Mẹo nhớ nhanh công thức tích phân từng phần môn Toán 12'),
	NULL
WHERE NOT EXISTS (
	SELECT 1 FROM mentions
	WHERE mentioned_user_id = (SELECT id FROM users WHERE username = 'binh_11')
	  AND post_id = (SELECT id FROM posts WHERE title = 'Mẹo nhớ nhanh công thức tích phân từng phần môn Toán 12')
);

INSERT INTO mentions (notified_at, mentioned_user_id, post_id, comment_id)
SELECT
	CURRENT_TIMESTAMP - INTERVAL '12 days',
	(SELECT id FROM users WHERE username = 'binh_11'),
	NULL,
	(SELECT id FROM comments WHERE content LIKE '%trường hợp suy biến bậc nhất%' LIMIT 1)
WHERE NOT EXISTS (
	SELECT 1 FROM mentions
	WHERE mentioned_user_id = (SELECT id FROM users WHERE username = 'binh_11')
	  AND comment_id = (SELECT id FROM comments WHERE content LIKE '%trường hợp suy biến bậc nhất%' LIMIT 1)
);

-- 8. Background Tasks (EmbeddingTasks & PostRescanTasks) & Cached PostSummary
INSERT INTO embedding_tasks (post_id, text_version, status, cycle_id, claim_token, lease_until, attempt_count, next_attempt_at, result_receipt, created_at)
SELECT
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	2, 'COMPLETED', '11111111-1111-1111-1111-111111111111', NULL, NULL, 1,
	CURRENT_TIMESTAMP - INTERVAL '12 days', 'OK', CURRENT_TIMESTAMP - INTERVAL '12 days'
WHERE NOT EXISTS (
	SELECT 1 FROM embedding_tasks
	WHERE post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
	  AND text_version = 2
);

INSERT INTO embedding_tasks (post_id, text_version, status, cycle_id, claim_token, lease_until, attempt_count, next_attempt_at, result_receipt, created_at)
SELECT
	(SELECT id FROM posts WHERE title = 'Mẹo nhớ nhanh công thức tích phân từng phần môn Toán 12'),
	1, 'INITIAL', '22222222-2222-2222-2222-222222222222', NULL, NULL, 0,
	CURRENT_TIMESTAMP, NULL, CURRENT_TIMESTAMP - INTERVAL '10 days'
WHERE NOT EXISTS (
	SELECT 1 FROM embedding_tasks
	WHERE post_id = (SELECT id FROM posts WHERE title = 'Mẹo nhớ nhanh công thức tích phân từng phần môn Toán 12')
	  AND text_version = 1
);

INSERT INTO post_rescan_tasks (post_id, scan_version, status, attempt_count, claim_token, lease_until, next_attempt_at, created_at)
SELECT
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m'),
	2, 'COMPLETED', 1, NULL, NULL, CURRENT_TIMESTAMP - INTERVAL '12 days', CURRENT_TIMESTAMP - INTERVAL '12 days'
WHERE NOT EXISTS (
	SELECT 1 FROM post_rescan_tasks
	WHERE post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
	  AND scan_version = 2
);

INSERT INTO post_summaries (content, created_at, source_text_version, post_id)
SELECT
	'Bài viết hướng dẫn quy trình giải phương trình bậc hai chứa tham số m gồm: kiểm tra hệ số a = 0 trước, tính delta/delta phẩy, kết hợp điều kiện Vi-ét và thử lại nghiệm ngoại lai.',
	CURRENT_TIMESTAMP - INTERVAL '1 hour',
	2,
	(SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
WHERE NOT EXISTS (
	SELECT 1 FROM post_summaries
	WHERE post_id = (SELECT id FROM posts WHERE title = 'Tổng hợp phương pháp giải phương trình bậc hai chứa tham số m')
);

COMMIT;
