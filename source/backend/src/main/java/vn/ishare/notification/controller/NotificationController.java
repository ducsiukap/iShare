package vn.ishare.notification.controller;

import io.swagger.v3.oas.annotations.Parameter;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.notification.dto.response.ChatUnreadView;
import vn.ishare.notification.dto.response.NotificationPageView;
import vn.ishare.notification.dto.response.NotificationTarget;
import vn.ishare.notification.dto.response.ReadAllReceipt;
import vn.ishare.notification.dto.response.ReadReceipt;
import vn.ishare.notification.dto.response.UnreadCountView;
import vn.ishare.notification.service.interfaces.NotificationQueryService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.notification.service.interfaces.NotificationTargetService;

@RestController
@RequestMapping(ApiPaths.V1 + "/notifications")
public class NotificationController {

	private final NotificationQueryService queryService;
	private final NotificationService notificationService;
	private final NotificationTargetService targetService;

	public NotificationController(
		NotificationQueryService queryService,
		NotificationService notificationService,
		NotificationTargetService targetService) {
		this.queryService = Objects.requireNonNull(queryService);
		this.notificationService = Objects.requireNonNull(notificationService);
		this.targetService = Objects.requireNonNull(targetService);
	}

	@GetMapping
	public ResponseEntity<ApiResponse<NotificationPageView>> list(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@RequestParam(defaultValue = "bell") String surface,
		@RequestParam(required = false) @Nullable String cursor) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", queryService.list(actor, surface, cursor));
	}

	@GetMapping("/unread-count")
	public ResponseEntity<ApiResponse<UnreadCountView>> unread(
		@Parameter(hidden = true) @Nullable CurrentUser actor) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", queryService.unread(actor));
	}

	@PostMapping("/{notificationId}/read")
	public ResponseEntity<ApiResponse<ReadReceipt>> markRead(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long notificationId) {
		return ApiResponse.of(HttpStatus.OK, "Đã đánh dấu đã đọc", notificationService.markRead(actor, notificationId));
	}

	@PostMapping("/read-all")
	public ResponseEntity<ApiResponse<ReadAllReceipt>> markAll(
		@Parameter(hidden = true) @Nullable CurrentUser actor) {
		return ApiResponse.of(HttpStatus.OK, "Đã đánh dấu tất cả đã đọc", notificationService.markAllRead(actor));
	}

	@GetMapping("/{notificationId}/target")
	public ResponseEntity<ApiResponse<NotificationTarget>> target(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long notificationId) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", targetService.resolve(actor, notificationId));
	}

	@GetMapping("/chat-unread-count")
	public ResponseEntity<ApiResponse<ChatUnreadView>> chatUnread(
		@Parameter(hidden = true) @Nullable CurrentUser actor) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", queryService.chatUnread(actor));
	}
}
