package vn.ishare.group.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record JoinBlockPage(List<JoinBlockRow> items, @Nullable String nextCursor) {}
