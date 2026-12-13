package vn.ishare.notification.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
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

	@Query("select count(n) from Notification n where n.recipient.id = :recipientId and n.isRead = false")
	long countUnread(@Param("recipientId") long recipientId);

	@Query("select n from Notification n where n.id = :id and n.recipient.id = :recipientId")
	Optional<Notification> findOwned(@Param("recipientId") long recipientId, @Param("id") long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select n from Notification n where n.id = :id and n.recipient.id = :recipientId")
	Optional<Notification> findOwnedForUpdate(@Param("recipientId") long recipientId, @Param("id") long id);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
		update Notification n
		set n.isRead = true
		where n.recipient.id = :recipientId and n.isRead = false
		""")
	long markAllOwnedUnread(@Param("recipientId") long recipientId);

	@Query("""
		select n from Notification n
		where n.recipient.id = :recipientId
		order by n.lastUpdatedAt desc, n.id desc
		""")
	List<Notification> pageOwnedHead(@Param("recipientId") long recipientId, Pageable pageable);

	@Query("""
		select n from Notification n
		where n.recipient.id = :recipientId
			and (n.lastUpdatedAt < :cursorUpdatedAt
				or (n.lastUpdatedAt = :cursorUpdatedAt and n.id < :cursorId))
		order by n.lastUpdatedAt desc, n.id desc
		""")
	List<Notification> pageOwnedAfter(
		@Param("recipientId") long recipientId,
		@Param("cursorUpdatedAt") Instant cursorUpdatedAt,
		@Param("cursorId") long cursorId,
		Pageable pageable);

	default List<Notification> pageOwned(
		long recipientId,
		@Nullable Instant cursorUpdatedAt,
		@Nullable Long cursorId,
		Pageable pageable) {
		if (cursorUpdatedAt == null || cursorId == null) {
			return pageOwnedHead(recipientId, pageable);
		}
		return pageOwnedAfter(recipientId, cursorUpdatedAt, cursorId, pageable);
	}

	@Query("""
		select case when count(n) > 0 then true else false end
		from Notification n
		where n.eventType = vn.ishare.notification.enums.NotificationEventType.NEW_FOLLOWER
			and n.actor.id = :actorId
			and n.recipient.id = :recipientId
		""")
	boolean existsFirstFollow(@Param("actorId") long actorId, @Param("recipientId") long recipientId);
}
