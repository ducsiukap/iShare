package vn.ishare.post.service.impl;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.response.AuthorView;
import vn.ishare.post.entity.Post;
import vn.ishare.user.dto.response.UserPresentation;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.entity.User;
import vn.ishare.user.service.interfaces.UserPresentationService;
import vn.ishare.user.service.interfaces.UserPresentationService.Surface;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Component
public class PostAuthorPresenter {

	private static final String ANONYMOUS_LABEL = "Thành viên ẩn danh";

	private final ViewerAccessService viewerAccessService;
	private final UserPresentationService userPresentationService;

	public PostAuthorPresenter(
		ViewerAccessService viewerAccessService,
		UserPresentationService userPresentationService) {
		this.viewerAccessService = viewerAccessService;
		this.userPresentationService = userPresentationService;
	}

	public AuthorView present(Post post, @Nullable CurrentUser viewer, boolean canReveal) {
		if (!canReveal || post.getAuthor() == null || post.getAuthor().getId() == null) {
			return new AuthorView(null, null, ANONYMOUS_LABEL, null, post.isAnonymous());
		}
		User author = post.getAuthor();
		long authorId = author.getId();
		ViewerContext viewerContext = viewerAccessService.resolveViewer(Optional.ofNullable(viewer));
		Map<Long, UserPresentation> presented = userPresentationService.present(
			Set.of(authorId), viewerContext, Surface.POST);
		UserPresentation presentation = presented.get(authorId);
		String displayName = presentation != null
			? presentation.displayName()
			: (author.getDisplayName() != null ? author.getDisplayName() : ANONYMOUS_LABEL);
		String avatarUrl = presentation != null ? presentation.avatarUrl() : null;
		return new AuthorView(
			authorId,
			author.getUsername(),
			displayName,
			avatarUrl,
			post.isAnonymous());
	}
}
