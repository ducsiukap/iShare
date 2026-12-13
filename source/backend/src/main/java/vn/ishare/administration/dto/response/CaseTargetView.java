package vn.ishare.administration.dto.response;

import org.jspecify.annotations.Nullable;

import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

/** What was reported. Only the account kind exists so far; other kinds add their own fields. */
public record CaseTargetView(
	String kind,
	long userId,
	String username,
	String displayName,
	AccountStatus status,
	UserRole role,
	@Nullable String avatarUrl) { }
