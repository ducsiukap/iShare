package vn.ishare.post.controller;

import vn.ishare.post.service.impl.ProfilePostReader;
import vn.ishare.post.dto.response.ProfilePostPage;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import vn.ishare.common.dto.response.ApiResponse;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.web.ApiPaths;

@RestController
@RequestMapping(ApiPaths.V1 + "/users/{userId}/posts")
public class ProfilePostController {
    private final ProfilePostReader reader;
    public ProfilePostController(ProfilePostReader reader) { this.reader = reader; }
    @GetMapping
    public ResponseEntity<ApiResponse<ProfilePostPage>> list(@PathVariable long userId,
        @RequestParam(defaultValue="posts") String tab, @RequestParam(required=false) String cursor,
        HttpServletRequest request) {
        Object state = request.getAttribute(CurrentUser.class.getName());
        var actor = state instanceof CurrentUser c ? c : null;
        return ResponseEntity.ok().header("Cache-Control", "no-store")
            .body(new ApiResponse<>(200, "Thành công", reader.list(userId, tab, cursor, actor)));
    }
}
