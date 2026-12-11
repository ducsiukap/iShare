package vn.ishare.post.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.post.entity.PostRescanTask;

public interface PostRescanTaskRepository extends JpaRepository<PostRescanTask, Long> {
	Optional<PostRescanTask> findByPostIdAndScanVersion(long postId, long scanVersion);
}
