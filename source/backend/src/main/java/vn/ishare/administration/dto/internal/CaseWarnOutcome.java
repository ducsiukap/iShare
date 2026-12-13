package vn.ishare.administration.dto.internal;

import java.time.Instant;

/**
 * Result of a warning command inside a case. {@code banRequestMarked} is only meaningful when
 * nothing was issued: it says whether the case now carries the ban-request flag.
 */
public record CaseWarnOutcome(WarnOutcome warning, long userId, boolean banRequestMarked, Instant expiresAt) { }
