package vn.ishare.administration.dto.response;

import java.time.Instant;

public record ClaimResult(long caseId, long holderId, Instant expiresAt) { }
