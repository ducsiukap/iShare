package vn.ishare.post.service.impl;

import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.LockedBy;
import vn.ishare.post.enums.PublishState;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;

@Component
public class PostLockPolicy {

	public boolean isSystemModOrAdmin(User user) {
		return user.getRole() == UserRole.MODERATOR || user.getRole() == UserRole.ADMIN;
	}

	public boolean isAuthor(Post post, long actorId) {
		return post.getAuthor() != null && Objects.equals(post.getAuthor().getId(), actorId);
	}

	public List<LockLevel> allowedActions(Post post, User actor, long actorId) {
		if (post.isPermanentlyDeleted() || post.getPublishState() == PublishState.DELETED) {
			return List.of();
		}
		if (isSystemModOrAdmin(actor)) {
			return List.of(LockLevel.NONE, LockLevel.COMMENT_LOCKED, LockLevel.FULLY_LOCKED);
		}
		if (isAuthor(post, actorId)) {
			if (post.getLockedBy() == LockedBy.MOD && post.getLockLevel() != LockLevel.NONE) {
				return List.of();
			}
			return List.of(LockLevel.NONE, LockLevel.COMMENT_LOCKED);
		}
		return List.of();
	}

	public @Nullable LockedBy resolveNextLockedBy(LockLevel targetLevel, boolean isStaff) {
		if (targetLevel == LockLevel.NONE) {
			return null;
		}
		return isStaff ? LockedBy.MOD : LockedBy.AUTHOR;
	}
}
