package vn.ishare.group.dto.response;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record GroupDirectoryPage(List<GroupCardView> items, @Nullable String nextCursor) {}
