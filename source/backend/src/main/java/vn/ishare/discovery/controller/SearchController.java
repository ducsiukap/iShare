package vn.ishare.discovery.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.SuggestResult;
import vn.ishare.discovery.service.interfaces.EntitySuggestService;

@RestController
@RequestMapping("/api/v1/search")
public class SearchController {
	private final EntitySuggestService suggestions;

	public SearchController(EntitySuggestService suggestions) {
		this.suggestions = suggestions;
	}

	/** Suggestions as the viewer types (the screen waits about 300 ms between keystrokes). */
	@GetMapping("/suggest")
	public ResponseEntity<ApiResponse<SuggestResult>> suggest(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor,
		@RequestParam(name = "q", required = false) String q) {
		return ResponseEntity.ok().header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", suggestions.suggest(actor, q)));
	}
}
