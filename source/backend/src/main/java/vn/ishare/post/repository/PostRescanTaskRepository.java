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
import vn.ishare.post.entity.PostRescanTask;

public interface PostRescanTaskRepository extends JpaRepository<PostRescanTask, Long> {
	Optional<PostRescanTask> findByPostIdAndScanVersion(long postId, long scanVersion);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from PostRescanTask t where t.id = :id")
	Optional<PostRescanTask> findByIdForUpdate(@Param("id") long id);

	@Query("""
		select t.id from PostRescanTask t
		where (t.status = vn.ishare.post.entity.PostRescanTask.TaskStatus.PENDING and t.nextAttemptAt <= :now)
		   or (t.status = vn.ishare.post.entity.PostRescanTask.TaskStatus.CLAIMED and t.leaseUntil <= :now)
		order by t.nextAttemptAt asc, t.id asc
		""")
	List<Long> findClaimableIds(@Param("now") Instant now, Pageable pageable);
}
