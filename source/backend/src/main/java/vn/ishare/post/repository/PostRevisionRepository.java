package vn.ishare.post.repository;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.PostRevision;

public interface PostRevisionRepository extends JpaRepository<PostRevision, Long> {

	boolean existsByPostId(long postId);

	@Query("""
		select r from PostRevision r
		where r.post.id = :postId
		order by r.editedAt desc, r.id desc
		""")
	List<PostRevision> findFirstPage(@Param("postId") long postId, Pageable pageable);

	@Query("""
		select r from PostRevision r
		where r.post.id = :postId
		  and (r.editedAt < :cursorTime or (r.editedAt = :cursorTime and r.id < :cursorId))
		order by r.editedAt desc, r.id desc
		""")
	List<PostRevision> findNextPage(
		@Param("postId") long postId,
		@Param("cursorTime") Instant cursorTime,
		@Param("cursorId") long cursorId,
		Pageable pageable
	);
}
