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
}
