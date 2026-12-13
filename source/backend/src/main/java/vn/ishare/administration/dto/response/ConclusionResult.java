package vn.ishare.administration.dto.response;

import java.time.Instant;

import vn.ishare.administration.enums.ReportConclusion;

public record ConclusionResult(long caseId, ReportConclusion conclusion, Instant concludedAt) { }
