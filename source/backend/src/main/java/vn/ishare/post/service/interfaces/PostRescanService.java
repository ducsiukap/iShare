package vn.ishare.post.service.interfaces;

import vn.ishare.post.entity.Post;

public interface PostRescanService {

	boolean enqueueIfNeeded(Post post, boolean isAdmin, boolean aiModOn);

	boolean enqueuePublishedRevision(Post post);
}
