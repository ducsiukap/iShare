package vn.ishare.administration.dto.internal;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.post.entity.Post;

/** What the workflow needs after a case is closed: who to tell, and with what. */
public record ConclusionOutcome(
	long caseId,
	ReportConclusion conclusion,
	String reason,
	Instant concludedAt,
	@Nullable Long subjectUserId,
	@Nullable Long notificationReportId,
	@Nullable Post publishedPost) { }
