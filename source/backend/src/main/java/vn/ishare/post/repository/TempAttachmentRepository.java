package vn.ishare.post.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.ishare.post.entity.TempAttachment;

public interface TempAttachmentRepository extends JpaRepository<TempAttachment, Long> {
	List<TempAttachment> findByIdInAndUploaderIdAndClaimedPostIdIsNull(List<Long> ids, long uploaderId);
}
