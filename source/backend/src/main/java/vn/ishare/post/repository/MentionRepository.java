package vn.ishare.post.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.post.entity.Mention;

public interface MentionRepository extends JpaRepository<Mention, Long> {
	List<Mention> findByPostId(long postId);
	List<Mention> findByCommentId(long commentId);
}
