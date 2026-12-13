package vn.ishare.administration.dto.internal;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.BanKind;

/** A ban just issued. {@code revokedSessionIds} lets the caller close live streams after commit. */
public record BanOutcome(long banId, long userId, BanKind kind, @Nullable Instant endsAt, boolean wasModerator, List<Long> revokedSessionIds) { }
