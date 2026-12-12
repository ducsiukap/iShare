package vn.ishare.post.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.post.dto.request.CreateDraftRequest;
import vn.ishare.post.dto.request.UpdatePostRequest;
import vn.ishare.post.dto.response.PostDraftView;

public interface PostAuthoringService {

	PostDraftView createDraft(CurrentUser actor, CreateDraftRequest request);

	PostDraftView update(CurrentUser actor, long postId, UpdatePostRequest request);
}
