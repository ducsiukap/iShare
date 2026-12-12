package vn.ishare.chat.controller;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.chat.dto.internal.ReadMarkResult;
import vn.ishare.chat.dto.request.MarkReadRequest;
import vn.ishare.chat.dto.response.ChatReadEvent;
import vn.ishare.chat.dto.response.MessageView;
import vn.ishare.chat.service.interfaces.ChatAccessService;
import vn.ishare.chat.service.interfaces.ChatRealtime;
import vn.ishare.chat.service.interfaces.MessageService;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.dto.response.CursorPage;
import vn.ishare.common.security.CurrentUser;

@RestController
@RequestMapping("/api/v1/conversations/{id}")
public class MessageController {
	private static final Logger LOG = LoggerFactory.getLogger(MessageController.class);

	private final ChatAccessService access;
	private final MessageService messages;
	private final ChatRealtime realtime;

	public MessageController(ChatAccessService access, MessageService messages, ChatRealtime realtime) {
		this.access = access;
		this.messages = messages;
		this.realtime = realtime;
	}

	@GetMapping("/messages")
	public ResponseEntity<ApiResponse<CursorPage<MessageView>>> getMessages(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("id") long id,
		@RequestParam(name = "cursor", required = false) String cursor) {
		access.requireChatEnabled(actor);
		return ResponseEntity.ok().header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", messages.history(actor.userId(), id, cursor)));
	}

	/** Moves the viewer's read marker; the {@code chat.read} event goes out only after the marker committed. */
	@PostMapping("/read")
	public ResponseEntity<Void> markRead(@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor,
		@PathVariable("id") long id, @Valid @RequestBody MarkReadRequest request) {
		access.requireChatEnabled(actor);
		ReadMarkResult result = messages.markRead(actor.userId(), id, request.lastMessageId());
		if (result.advanced()) {
			try {
				realtime.pushRead(result.activeMemberIds(), new ChatReadEvent(id, actor.userId(), result.lastReadMessageId()));
			} catch (RuntimeException failure) {
				// SSE is best effort: the marker is saved and a reconnect reloads it from the database.
				LOG.warn("chat.read push failed for conversation {}", id);
			}
		}
		return ResponseEntity.noContent().build();
	}
}
