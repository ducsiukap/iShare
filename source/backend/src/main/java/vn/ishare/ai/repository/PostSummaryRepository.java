package vn.ishare.ai.repository;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.ai.entity.PostSummary;

public interface PostSummaryRepository extends JpaRepository<PostSummary, Long> {

	Optional<PostSummary> findByPostId(Long postId);

	@Modifying
	@Query("delete from PostSummary s where s.post.id = :postId")
	int deleteByPostId(@Param("postId") Long postId);

	@Modifying
	@Query("delete from PostSummary s where s.createdAt <= :cutoff")
	int deleteExpired(@Param("cutoff") Instant cutoff);
}
