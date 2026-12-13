package vn.ishare.notification.controller;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;
import vn.ishare.notification.dto.request.GlobalChatMuteRequest;
import vn.ishare.notification.dto.response.MuteStateView;
import vn.ishare.notification.service.interfaces.MuteService;

@RestController
@RequestMapping(ApiPaths.V1)
public class MuteController {

	private final MuteService muteService;

	public MuteController(MuteService muteService) {
		this.muteService = Objects.requireNonNull(muteService);
	}

	@GetMapping("/posts/{postId}/mute")
	public ResponseEntity<ApiResponse<MuteStateView>> getPostMute(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long postId) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", muteService.getPostMute(actor, postId));
	}

	@PutMapping("/posts/{postId}/mute")
	public ResponseEntity<ApiResponse<MuteStateView>> mutePost(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long postId) {
		return ApiResponse.of(HttpStatus.OK, "Đã tắt thông báo bài viết", muteService.setPostMute(actor, postId, true));
	}

	@DeleteMapping("/posts/{postId}/mute")
	public ResponseEntity<ApiResponse<MuteStateView>> unmutePost(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long postId) {
		return ApiResponse.of(HttpStatus.OK, "Đã bật thông báo bài viết", muteService.setPostMute(actor, postId, false));
	}

	@PutMapping("/conversations/{conversationId}/mute")
	public ResponseEntity<ApiResponse<MuteStateView>> muteConversation(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long conversationId) {
		return ApiResponse.of(
			HttpStatus.OK,
			"Đã tắt thông báo cuộc trò chuyện",
			muteService.setConversationMute(actor, conversationId, true)
		);
	}

	@DeleteMapping("/conversations/{conversationId}/mute")
	public ResponseEntity<ApiResponse<MuteStateView>> unmuteConversation(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@PathVariable long conversationId) {
		return ApiResponse.of(
			HttpStatus.OK,
			"Đã bật thông báo cuộc trò chuyện",
			muteService.setConversationMute(actor, conversationId, false)
		);
	}

	@GetMapping("/me/notification-settings")
	public ResponseEntity<ApiResponse<MuteStateView>> getGlobalChatMute(
		@Parameter(hidden = true) @Nullable CurrentUser actor) {
		return ApiResponse.of(HttpStatus.OK, "Thành công", muteService.getGlobalChatMute(actor));
	}

	@PutMapping("/me/notification-settings")
	public ResponseEntity<ApiResponse<MuteStateView>> setGlobalChatMute(
		@Parameter(hidden = true) @Nullable CurrentUser actor,
		@Valid @RequestBody GlobalChatMuteRequest request) {
		return ApiResponse.of(
			HttpStatus.OK,
			"Đã cập nhật cài đặt thông báo Chat",
			muteService.setGlobalChatMute(actor, Boolean.TRUE.equals(request.allChatMuted()))
		);
	}
}
