package vn.ishare.group.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record JoinRequestPage(List<JoinRequestView> items, @Nullable String nextCursor) {}
