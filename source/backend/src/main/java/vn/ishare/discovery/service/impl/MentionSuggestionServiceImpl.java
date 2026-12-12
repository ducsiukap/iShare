package vn.ishare.discovery.service.impl;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.MentionSuggestionView;
import vn.ishare.discovery.service.interfaces.MentionSuggestionService;
import vn.ishare.post.repository.PostRepository;
import vn.ishare.user.service.interfaces.UserMentionQueryService;

@Service
public class MentionSuggestionServiceImpl implements MentionSuggestionService {

	private static final int MAX_SUGGESTIONS = 5;

	private final UserMentionQueryService userMentionQueryService;
	private final PostRepository postRepository;

	public MentionSuggestionServiceImpl(
		UserMentionQueryService userMentionQueryService,
		PostRepository postRepository) {
		this.userMentionQueryService = userMentionQueryService;
		this.postRepository = postRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public List<MentionSuggestionView> suggest(
		CurrentUser actor,
		@Nullable String query,
		@Nullable String contextKind,
		@Nullable Long postId,
		@Nullable Long groupId) {
		if (actor == null) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		Long resolvedGroupId = groupId;
		if (resolvedGroupId == null && postId != null) {
			resolvedGroupId = postRepository.findById(postId)
				.map(p -> p.getGroup() != null ? p.getGroup().getId() : null)
				.orElse(null);
		}
		return userMentionQueryService.suggest(actor, query, resolvedGroupId, MAX_SUGGESTIONS);
	}
}
