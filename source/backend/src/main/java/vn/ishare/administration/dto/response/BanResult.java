package vn.ishare.administration.dto.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.BanKind;

/** {@code endsAt} is null for a permanent ban. */
public record BanResult(long banId, long userId, BanKind kind, @Nullable Instant endsAt, Instant expiresAt) { }
