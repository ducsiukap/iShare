package vn.ishare.post.service.interfaces;

import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.storage.StoredFile;
import vn.ishare.post.dto.response.UploadView;
import vn.ishare.post.entity.Post;
import vn.ishare.post.entity.PostAttachment;

public interface PostAttachmentService {

	UploadView uploadTemp(CurrentUser actor, MultipartFile file);

	List<PostAttachment> claimForPost(long actorId, Post post, List<Long> tempIds);

	void deleteAfterCommit(List<StoredFile> files);
}
