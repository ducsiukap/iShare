package vn.ishare.workflow.controller;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.chat.dto.request.SendMessageRequest;
import vn.ishare.chat.dto.response.MessageResponse;
import vn.ishare.chat.service.interfaces.ChatAccessService;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.workflow.service.interfaces.ChatWorkflowService;

@RestController
public class ChatWorkflowController {
	private final ChatAccessService access;
	private final ChatWorkflowService workflow;

	public ChatWorkflowController(ChatAccessService access, ChatWorkflowService workflow) {
		this.access = access;
		this.workflow = workflow;
	}

	/** Text only: a multipart body is refused by the JSON-only mapping with 415 (FR-M16-05.04). */
	@PostMapping(value = "/api/v1/conversations/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<MessageResponse>> sendMessage(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("id") long conversationId,
		@Valid @RequestBody SendMessageRequest request) {
		access.requireChatEnabled(actor);
		MessageResponse body = MessageResponse.from(workflow.sendMessage(actor.userId(), conversationId, request.content()));
		return ResponseEntity.status(201).header("Cache-Control", "no-store").body(new ApiResponse<>(201, "Đã gửi", body));
	}
}
