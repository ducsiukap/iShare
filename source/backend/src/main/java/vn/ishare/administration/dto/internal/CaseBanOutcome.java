package vn.ishare.administration.dto.internal;

import java.time.Instant;

public record CaseBanOutcome(BanOutcome ban, Instant expiresAt) { }
