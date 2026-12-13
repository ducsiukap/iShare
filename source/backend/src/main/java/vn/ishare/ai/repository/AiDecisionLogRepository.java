package vn.ishare.ai.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.ai.entity.AiDecisionLog;

public interface AiDecisionLogRepository extends JpaRepository<AiDecisionLog, Long> {

	Optional<AiDecisionLog> findByLogicalCallId(UUID logicalCallId);

	List<AiDecisionLog> findByPostIdOrderByCreatedAtAscIdAsc(Long postId);

	List<AiDecisionLog> findByCommentIdOrderByCreatedAtAscIdAsc(Long commentId);
}
