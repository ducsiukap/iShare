package vn.ishare.discovery.dto.request;
import org.jspecify.annotations.Nullable;
import vn.ishare.discovery.enums.*;
public record SearchPostsRequest(String q,@Nullable Long topicId,@Nullable String tag,SearchTimeRange time,boolean following,SearchSort sort,@Nullable String cursor) {}
