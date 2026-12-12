package vn.ishare.chat.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import vn.ishare.chat.dto.request.OpenDirectRequest;
import vn.ishare.chat.dto.response.ConversationDetailView;
import vn.ishare.chat.dto.response.ConversationRef;
import vn.ishare.chat.dto.response.ConversationView;
import vn.ishare.chat.service.interfaces.ChatAccessService;
import vn.ishare.chat.service.interfaces.ConversationService;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.dto.response.CursorPage;
import vn.ishare.common.security.CurrentUser;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {
	private final ChatAccessService access;
	private final ConversationService conversations;

	public ConversationController(ChatAccessService access, ConversationService conversations) {
		this.access = access;
		this.conversations = conversations;
	}

	@GetMapping
	public ResponseEntity<ApiResponse<CursorPage<ConversationView>>> getInbox(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor,
		@RequestParam(name = "cursor", required = false) String cursor) {
		access.requireChatEnabled(actor);
		return noStore(conversations.inbox(actor.userId(), cursor));
	}

	@GetMapping("/{id}")
	public ResponseEntity<ApiResponse<ConversationDetailView>> getConversation(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("id") long id) {
		access.requireChatEnabled(actor);
		return noStore(conversations.getDetail(actor.userId(), id));
	}

	/** Opens the 1-1 conversation with a user, creating it when the pair has none yet. */
	@PostMapping("/direct")
	public ResponseEntity<ApiResponse<ConversationRef>> openDirect(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor,
		@Valid @RequestBody OpenDirectRequest request) {
		access.requireChatEnabled(actor);
		return noStore(new ConversationRef(conversations.openDirect(actor, request.userId())));
	}

	private static <T> ResponseEntity<ApiResponse<T>> noStore(T data) {
		return ResponseEntity.ok().header("Cache-Control", "no-store").body(new ApiResponse<>(200, "Thành công", data));
	}
}
