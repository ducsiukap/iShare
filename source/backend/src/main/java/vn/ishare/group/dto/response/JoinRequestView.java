package vn.ishare.group.dto.response;

import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupJoinRequestStatus;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;

public record JoinRequestView(
	long requestId,
	PresentedUser requester,
	@Nullable String answer,
	GroupJoinRequestStatus status
) {}
