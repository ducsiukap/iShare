package vn.ishare.post.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.RevisionPage;

public interface PostRevisionQueryService {

	RevisionPage listRevisions(
		long postId,
		@Nullable CurrentUser viewer,
		@Nullable String cursor,
		@Nullable Integer limit);
}
