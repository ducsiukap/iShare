package vn.ishare.administration.dto.response;

import org.jspecify.annotations.Nullable;

import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

/** The target and its author, visible only through the case authorization gate. */
public record CaseTargetView(
	String kind,
	long userId,
	String username,
	String displayName,
	AccountStatus status,
	UserRole role,
	@Nullable String avatarUrl,
	@Nullable Long contentId,
	@Nullable String contentTitle,
	@Nullable String contentText) {
	public CaseTargetView(String kind, long userId, String username, String displayName, AccountStatus status,
		UserRole role, @Nullable String avatarUrl) {
		this(kind, userId, username, displayName, status, role, avatarUrl, null, null, null);
	}
}
