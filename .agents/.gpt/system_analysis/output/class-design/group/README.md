# Thiết kế module Group

[Vietnamese Doc] — 07/12/2026. Thành viên1;15 hành trình/21 SC mới,6 AUT có mapping. Một design.md mỗi luồng, 30 class và 36 sequence/66 SVG. Chưa code/runtime; user review pending và còn source/schema decisions.

Đọc [REVIEW.md](REVIEW.md) trước khi gen code để nắm baseline membership, queue version, ownership và GAP. Không tự coi constructor/method đề xuất hoặc migration là implementation đã có.

| # | Tài liệu cuối | SC-M11 | AUT-M11 | Class / sequence | E / terminal | IMP |
|---|---|---|---|---|---|---|
| 1 | [Tạo nhóm và trở thành Owner](create-group/design.md) | 001 | — | 2 / 2 | 10 / 8 | 8 |
| 2 | [Sửa thông tin và cài đặt nhóm](edit-group/design.md) | 002 | 001 | 2 / 2 | 17 / 15 | 8 |
| 3 | [Xóa mềm nhóm](delete-group/design.md) | 003 | — | 2 / 2 | 8 / 9 | 7 |
| 4 | [Xem danh sách nhóm](browse-groups/design.md) | 004 | — | 2 / 2 | 3 / 4 | 7 |
| 5 | [Xem trang và nội dung nhóm theo quyền](view-group/design.md) | 005 | 006 | 2 / 4 | 17 / 18 | 8 |
| 6 | [Xem danh sách thành viên và vai trò](view-members/design.md) | 006 | — | 2 / 2 | 7 / 8 | 7 |
| 7 | [Gia nhập hoặc rút yêu cầu đang chờ](join-withdraw-group/design.md) | 007, 008 | 005 | 2 / 2 | 20 / 22 | 9 |
| 8 | [Mời và vào nhóm qua link](invite-to-group/design.md) | 009 | 005 | 2 / 3 | 10 / 11 | 8 |
| 9 | [Duyệt hoặc từ chối yêu cầu gia nhập](review-join-requests/design.md) | 010 | 005 | 2 / 2 | 12 / 13 | 8 |
| 10 | [Chặn, xem và bỏ chặn yêu cầu gia nhập](manage-join-blocks/design.md) | 011, 012, 013 | — | 2 / 2 | 25 / 27 | 9 |
| 11 | [Bổ nhiệm và giáng Group Mod](manage-group-moderators/design.md) | 014, 015 | 005 | 2 / 2 | 19 / 21 | 7 |
| 12 | [Kick thành viên](kick-member/design.md) | 016 | 005 | 2 / 2 | 14 / 15 | 8 |
| 13 | [Rời nhóm và kế nhiệm Owner](leave-and-succeed-owner/design.md) | 017 | 002, 005 | 2 / 3 | 10 / 11 | 10 |
| 14 | [Hàng chờ, nhận và duyệt bài nhóm](review-group-posts/design.md) | 019, 020, 021 | 003, 004, 005 | 2 / 4 | 37 / 40 | 12 |
| 15 | [Gỡ bài hoặc bình luận theo quyền nhóm](remove-group-content/design.md) | 022 | 005 | 2 / 2 | 13 / 14 | 10 |

[Checklist tổng](../CHECKLIST.md) · [Coverage](../coverage-register.md) · [Manifest](../flow-manifest.json)
