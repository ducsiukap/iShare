package vn.ishare.user.service.interfaces;

import java.util.List;
import vn.ishare.user.dto.response.UserSuggestion;

public interface UserSearchService {

	/**
	 * People whose display name or username contains the text, ignoring case and Vietnamese accents (typing
	 * "dao ham" finds "Đạo Hàm"), with near matches (typos) after the direct ones. The viewer is never listed.
	 */
	List<UserSuggestion> suggestUsers(@org.jspecify.annotations.Nullable Long viewerId, String query, int limit);
}
