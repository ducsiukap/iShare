package vn.ishare.chat.dto.internal;

import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.AccountStatus;

/** An ACTIVE member whose read marker reaches the newest message. */
public record ReaderRow(
	long userId,
	@Nullable String username,
	@Nullable String displayName,
	@Nullable String avatar,
	AccountStatus status) { }
