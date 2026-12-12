package vn.ishare.notification.repository;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.notification.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	@Query("""
		select n from Notification n
		where n.recipient.id = :recipientId
			and n.eventType = vn.ishare.notification.enums.NotificationEventType.POST_UPVOTED
			and n.post.id = :postId
			and n.occurredAt > :windowStart
		order by n.occurredAt desc, n.id desc
		""")
	Optional<Notification> findActivePostUpvoteWindow(
		@Param("recipientId") long recipientId,
		@Param("postId") long postId,
		@Param("windowStart") Instant windowStart);

	@Query("""
		select n from Notification n
		where n.recipient.id = :recipientId
			and n.eventType = vn.ishare.notification.enums.NotificationEventType.COMMENT_UPVOTED
			and n.comment.id = :commentId
			and n.occurredAt > :windowStart
		order by n.occurredAt desc, n.id desc
		""")
	Optional<Notification> findActiveCommentUpvoteWindow(
		@Param("recipientId") long recipientId,
		@Param("commentId") long commentId,
		@Param("windowStart") Instant windowStart);
}
