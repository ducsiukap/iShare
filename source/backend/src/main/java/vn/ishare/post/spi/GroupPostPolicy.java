package vn.ishare.post.spi;

import org.jspecify.annotations.Nullable;

/** SPI declared by post (layer 4) and implemented by group (layer 5) without upward imports. */
public interface GroupPostPolicy {

	ComposeGrant evaluateCompose(long actorId, @Nullable Long groupId, boolean isAdmin);

	/** Holds the group row until the caller's write transaction commits. Call before locking the post. */
	boolean lockGroupForPostAccess(long groupId);

	ReadGrant evaluateNormalRead(@Nullable Long viewerId, @Nullable Long groupId);

	boolean canEditOwnContent(long actorId, @Nullable Long groupId);

	boolean canInteract(@Nullable Long actorId, @Nullable Long groupId);

	record ComposeGrant(boolean allowed, boolean anonymousAllowed, boolean preApprovalOn, boolean isOwner) {}

	record ReadGrant(boolean allowed, boolean canRevealAnonymous) {}
}
