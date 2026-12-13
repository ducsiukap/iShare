package vn.ishare.administration.dto.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.WarningLevel;

public record WarningResult(long warningId, long userId, WarningLevel level, int warningCount, @Nullable Instant probationEndsAt, Instant expiresAt) { }
