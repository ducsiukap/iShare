package vn.ishare.post.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.post.entity.PostAttachment;

public interface PostAttachmentRepository extends JpaRepository<PostAttachment, Long> {
	List<PostAttachment> findByPostIdOrderByIdAsc(long postId);
}
