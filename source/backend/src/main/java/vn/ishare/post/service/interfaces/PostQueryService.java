package vn.ishare.post.service.interfaces;

import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.PostDetailView;
import vn.ishare.post.entity.Post;

public interface PostQueryService {

	PostDetailView getDetail(long postId, @Nullable CurrentUser viewer);

	PostReadSnapshot requireNormalRead(long postId, @Nullable CurrentUser viewer);

	record PostReadSnapshot(Post post, boolean isAuthor, boolean canRevealAnonymous) {}
}
