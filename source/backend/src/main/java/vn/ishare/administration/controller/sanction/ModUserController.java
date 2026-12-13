package vn.ishare.administration.controller.sanction;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ishare.administration.dto.response.UserSanctionsView;
import vn.ishare.administration.service.interfaces.sanction.UserSanctionQueryService;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;

/** The sanction record of one account (SCR-M08-07). The path already limits it to Moderators and Admins. */
@RestController
@RequestMapping(ApiPaths.MOD + "/users")
public class ModUserController {

	private final UserSanctionQueryService sanctions;

	public ModUserController(UserSanctionQueryService sanctions) {
		this.sanctions = sanctions;
	}

	@GetMapping("/{userId}")
	public ResponseEntity<ApiResponse<UserSanctionsView>> get(
		@io.swagger.v3.oas.annotations.Parameter(hidden = true) CurrentUser actor, @PathVariable("userId") long userId) {
		return ResponseEntity.ok().header("Cache-Control", "no-store")
			.body(new ApiResponse<>(200, "Thành công", sanctions.get(actor, userId)));
	}
}
