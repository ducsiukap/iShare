package vn.ishare.post.service.impl;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.spi.GroupPostPolicy;

@Component
public class PostReadPolicy {

	public boolean isAuthor(Post post, @Nullable CurrentUser viewer) {
		return viewer != null
			&& post.getAuthor() != null
			&& Objects.equals(post.getAuthor().getId(), viewer.userId());
	}

	public boolean canNormalRead(Post post, @Nullable CurrentUser viewer, GroupPostPolicy.ReadGrant groupGrant) {
		if (post.isPermanentlyDeleted()) {
			return false;
		}
		if (isAuthor(post, viewer)) {
			return true;
		}
		if (post.getPublishState() != PublishState.PUBLISHED || post.getModState() != ModState.NORMAL) {
			return false;
		}
		if (post.isRemovedFromGroup()) {
			return groupGrant.allowed() && groupGrant.canRevealAnonymous();
		}
		return post.getGroup() == null || groupGrant.allowed();
	}

	public boolean canRevealAnonymous(Post post, @Nullable CurrentUser viewer, GroupPostPolicy.ReadGrant groupGrant) {
		if (!post.isAnonymous()) {
			return true;
		}
		if (viewer == null) {
			return false;
		}
		return isAuthor(post, viewer) || groupGrant.canRevealAnonymous();
	}
}
