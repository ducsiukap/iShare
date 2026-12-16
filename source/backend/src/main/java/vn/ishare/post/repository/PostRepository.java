package vn.ishare.post.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.Post;

public interface PostRepository extends JpaRepository<Post, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Post p where p.id = :id")
	Optional<Post> findByIdForUpdate(@Param("id") long id);

	@Query("select p.group.id from Post p where p.id = :id")
	Optional<Long> findGroupId(@Param("id") long id);

	@Query("select p.author.id from Post p where p.id = :id")
	Optional<Long> findAuthorId(@Param("id") long id);

	@Query("""
		select p.id from Post p
		where p.publishState = vn.ishare.post.enums.PublishState.DELETED
		  and p.isPermanentlyDeleted = false
		  and p.deletedAt <= :cutoff
		  and p.id > :cursor
		order by p.id asc
		""")
	List<Long> findExpiredDeletedIds(@Param("cutoff") Instant cutoff, @Param("cursor") long cursor, Pageable pageable);

	@Query("""
		select p.id from Post p
		where p.publishState = vn.ishare.post.enums.PublishState.PENDING
		  and p.isInReviewQueue = false
		  and p.isAwaitingGroupReview = false
		  and p.isPermanentlyDeleted = false
		order by p.updatedAt asc, p.id asc
		""")
	List<Long> findPendingScanIds(Pageable pageable);

	@Query("""
		select p.id from Post p
		where p.publishState = vn.ishare.post.enums.PublishState.PUBLISHED
		  and p.isPermanentlyDeleted = false
		  and p.needsEmbedding = true
		order by p.updatedAt asc, p.id asc
		""")
	List<Long> findEmbeddingCandidateIds(Pageable pageable);

	@Query("""
		select p from Post p
		where p.group.id = :groupId
		  and p.publishState = vn.ishare.post.enums.PublishState.PUBLISHED
		  and p.modState = vn.ishare.post.enums.ModState.NORMAL
		  and p.isPermanentlyDeleted = false
		  and p.isRemovedFromGroup = false
		order by p.publishedAt desc, p.id desc
		""")
	List<Post> findGroupPublishedFirstPage(@Param("groupId") long groupId, Pageable pageable);

	@Query("""
		select p from Post p
		where p.group.id = :groupId
		  and p.publishState = vn.ishare.post.enums.PublishState.PUBLISHED
		  and p.modState = vn.ishare.post.enums.ModState.NORMAL
		  and p.isPermanentlyDeleted = false
		  and p.isRemovedFromGroup = false
		  and (p.publishedAt < :cursorTime or (p.publishedAt = :cursorTime and p.id < :cursorId))
		order by p.publishedAt desc, p.id desc
		""")
	List<Post> findGroupPublishedAfterCursor(
		@Param("groupId") long groupId,
		@Param("cursorTime") Instant cursorTime,
		@Param("cursorId") long cursorId,
		Pageable pageable);
	@Query("""
		select p from Post p
		where p.group.id = :groupId
		  and p.publishState = vn.ishare.post.enums.PublishState.PENDING
		  and p.isAwaitingGroupReview = true
		  and p.isInReviewQueue = false
		  and p.isPermanentlyDeleted = false
		order by p.createdAt asc, p.id asc
		""")
	List<Post> findGroupQueueFirstPage(@Param("groupId") long groupId, Pageable pageable);

	@Query("""
		select p from Post p
		where p.group.id = :groupId
		  and p.publishState = vn.ishare.post.enums.PublishState.PENDING
		  and p.isAwaitingGroupReview = true
		  and p.isInReviewQueue = false
		  and p.isPermanentlyDeleted = false
		  and (p.createdAt > :cursorTime or (p.createdAt = :cursorTime and p.id > :cursorId))
		order by p.createdAt asc, p.id asc
		""")
	List<Post> findGroupQueueAfterCursor(
		@Param("groupId") long groupId,
		@Param("cursorTime") Instant cursorTime,
		@Param("cursorId") long cursorId,
		Pageable pageable);

	@Query("""
		select p.id from Post p
		where p.publishState = vn.ishare.post.enums.PublishState.PENDING
		  and p.isAwaitingGroupReview = true
		  and p.groupHolder is not null
		  and p.lastHolderActionAt <= :cutoff
		order by p.lastHolderActionAt asc, p.id asc
		""")
	List<Long> findDueGroupHoldIds(@Param("cutoff") Instant cutoff, Pageable pageable);
}
