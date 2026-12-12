package vn.ishare.chat.service.impl;

import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.AccountStatus;

/** How a sender or partner is shown in chat (BR-M16-19, BR-M16-26). Names are never stored masked. */
record ChatIdentity(String displayName, @Nullable String avatarUrl, String state) {
	static final String DELETED_NAME = "[Người dùng đã xóa]";
	static final String DEACTIVATED_NAME = "Tài khoản tạm thời vô hiệu hoá";

	static ChatIdentity of(AccountStatus status, @Nullable String displayName, @Nullable String username,
		@Nullable String avatar) {
		return switch (status) {
			case DELETED -> new ChatIdentity(DELETED_NAME, null, "deleted");
			case DEACTIVATED -> new ChatIdentity(DEACTIVATED_NAME, null, "deactivated");
			// BANNED looks like an ordinary account (FR-M16-04.12).
			case ACTIVE, BANNED -> new ChatIdentity(
				displayName != null ? displayName : username != null ? username : "Người dùng", avatar, "active");
		};
	}
}
