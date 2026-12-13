package vn.ishare.group.mapper;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.group.dto.response.GroupQueuePageView;
import vn.ishare.group.dto.response.HolderView;
import vn.ishare.group.dto.response.QueueCommandView;
import vn.ishare.group.dto.response.QueuePostView;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.spi.GroupUserPort.PresentedUser;
import vn.ishare.post.entity.Post;

@Component
public class QueueMapper {

	private static final Duration LEASE_DURATION = Duration.ofMinutes(30);

	public GroupQueuePageView page(
		List<Post> posts,
		Map<Long, PresentedUser> holderPresentations,
		long viewerMemberId,
		GroupRole viewerRole,
		long viewerUserId,
		Instant now,
		@Nullable String nextCursor) {
		List<QueuePostView> items = posts.stream()
			.map(p -> postView(p, holderPresentations, viewerMemberId, viewerRole, viewerUserId, now))
			.toList();
		return new GroupQueuePageView(items, nextCursor);
	}

	public QueuePostView postView(
		Post post,
		Map<Long, PresentedUser> holderPresentations,
		long viewerMemberId,
		GroupRole viewerRole,
		long viewerUserId,
		Instant now) {
		HolderView holder = holderView(post, holderPresentations, now);
		boolean isOwnPost = post.getAuthor() != null && Objects.equals(post.getAuthor().getId(), viewerUserId);
		boolean canDecide = !(viewerRole == GroupRole.GROUP_MOD && isOwnPost)
			&& holder != null
			&& holder.memberId() == viewerMemberId;
		return new QueuePostView(
			post.getId() != null ? post.getId() : 0L,
			post.getTitle(),
			post.getContent(),
			post.isAnonymous(),
			post.getPublishState(),
			holder,
			post.getGroupReviewVersion(),
			post.getGroupHoldVersion(),
			canDecide,
			post.getCreatedAt());
	}

	public QueueCommandView command(Post post, Map<Long, PresentedUser> holderPresentations, Instant now) {
		return new QueueCommandView(
			post.getId() != null ? post.getId() : 0L,
			post.getPublishState(),
			holderView(post, holderPresentations, now),
			post.getGroupReviewVersion(),
			post.getGroupHoldVersion());
	}

	private static @Nullable HolderView holderView(
		Post post,
		Map<Long, PresentedUser> holderPresentations,
		Instant now) {
		GroupMember holder = post.getGroupHolder();
		Instant lastActionAt = post.getLastHolderActionAt();
		if (holder == null || lastActionAt == null) {
			return null;
		}
		Instant expiresAt = lastActionAt.plus(LEASE_DURATION);
		if (!now.isBefore(expiresAt)) {
			return null;
		}
		long uid = holder.getUser() != null && holder.getUser().getId() != null ? holder.getUser().getId() : 0L;
		PresentedUser pu = holderPresentations.get(uid);
		String displayName = pu != null ? pu.displayName() : "Quản trị viên";
		return new HolderView(
			holder.getId() != null ? holder.getId() : 0L,
			displayName,
			lastActionAt,
			expiresAt);
	}
}
