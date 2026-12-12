package vn.ishare.discovery.dto.response;

import java.util.List;
import vn.ishare.user.dto.response.UserSuggestion;

/** Suggestions while typing. Only people for now; tags, topics and groups arrive with the search feature (M06). */
public record SuggestResult(List<UserSuggestion> users) {
	public SuggestResult {
		users = List.copyOf(users);
	}
}
