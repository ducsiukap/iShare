package vn.ishare.administration.dto.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.WarningLevel;
import vn.ishare.user.enums.UserRole;

/** The account a case is about, with its warning standing after any lapsed probation (BR-M08-30). */
public record SubjectView(
	long userId,
	String username,
	String displayName,
	UserRole role,
	WarningLevel warningLevel,
	int warningCount,
	@Nullable Instant probationEndsAt,
	boolean hasActiveBan) { }
