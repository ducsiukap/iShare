package vn.ishare.notification.spi;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Port from notification (layer 7) to interaction (layer 5) for follower fanout on first public post.
 */
public interface NotificationInteractionPort {

	FollowerPage currentUserFollowers(long authorId, @Nullable Long afterFollowerId, int limit);

	record FollowerPage(List<Long> followerIds, @Nullable Long nextCursor) {}
}
