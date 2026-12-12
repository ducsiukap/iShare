package vn.ishare.post.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ishare.post.entity.EmbeddingTask;
import vn.ishare.post.entity.EmbeddingTask.TaskStatus;

public interface EmbeddingTaskRepository extends JpaRepository<EmbeddingTask, Long> {

	Optional<EmbeddingTask> findByPostIdAndTextVersion(long postId, long textVersion);

	@Query("""
		select t from EmbeddingTask t
		where t.status = :status
			and t.nextAttemptAt <= :now
			and (t.leaseUntil is null or t.leaseUntil <= :now)
		order by t.id asc
		""")
	List<EmbeddingTask> findClaimable(
		@Param("status") TaskStatus status,
		@Param("now") Instant now,
		Pageable pageable);
}
