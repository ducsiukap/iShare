package vn.ishare.post.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.post.entity.EmbeddingTask;

public interface EmbeddingTaskRepository extends JpaRepository<EmbeddingTask, Long> {
	Optional<EmbeddingTask> findByPostIdAndTextVersion(long postId, long textVersion);
}
