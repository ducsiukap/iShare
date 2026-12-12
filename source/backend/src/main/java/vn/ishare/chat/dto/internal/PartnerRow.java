package vn.ishare.chat.dto.internal;

import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.AccountStatus;

/** The other person of a 1-1 conversation, before identity masking. */
public record PartnerRow(
	long userId,
	@Nullable String username,
	@Nullable String displayName,
	@Nullable String avatar,
	AccountStatus status) { }
