package vn.ishare.discovery.controller;

import vn.ishare.common.web.ApiPaths;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.MentionSuggestionView;
import vn.ishare.discovery.service.interfaces.MentionSuggestionService;

@RestController
@RequestMapping(ApiPaths.V1 + "/discovery/mention-suggestions")
public class MentionSuggestionController {

	private final MentionSuggestionService mentionSuggestionService;

	public MentionSuggestionController(MentionSuggestionService mentionSuggestionService) {
		this.mentionSuggestionService = mentionSuggestionService;
	}

	@GetMapping
	public ApiResponse<List<MentionSuggestionView>> suggest(
		HttpServletRequest request,
		@RequestParam(name = "q", required = false) @Nullable String q,
		@RequestParam(name = "contextKind", required = false) @Nullable String contextKind,
		@RequestParam(name = "postId", required = false) @Nullable Long postId,
		@RequestParam(name = "groupId", required = false) @Nullable Long groupId) {
		Object state = request.getAttribute(CurrentUser.class.getName());
		if (!(state instanceof CurrentUser viewer)) {
			throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
		}
		return new ApiResponse<>(
			200,
			"Thành công",
			mentionSuggestionService.suggest(viewer, q, contextKind, postId, groupId));
	}
}
