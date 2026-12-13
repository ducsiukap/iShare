package vn.ishare.notification.dto.response;

import org.jspecify.annotations.Nullable;

public record ProposalPresentationView(
	long id,
	String state,
	@Nullable String choice,
	boolean canRespond) {}
