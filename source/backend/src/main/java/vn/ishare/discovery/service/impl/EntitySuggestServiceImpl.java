package vn.ishare.discovery.service.impl;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.SuggestResult;
import vn.ishare.discovery.service.interfaces.EntitySuggestService;
import vn.ishare.user.service.interfaces.UserSearchService;

@Service
public class EntitySuggestServiceImpl implements EntitySuggestService {
	static final int MAX_QUERY_LENGTH = 50;
	static final int MAX_USERS = 8;

	private final UserSearchService users;

	public EntitySuggestServiceImpl(UserSearchService users) {
		this.users = users;
	}

	@Override
	public SuggestResult suggest(CurrentUser viewer, @Nullable String q) {
		String text = q == null ? "" : q.strip();
		if (text.isEmpty()) return new SuggestResult(List.of());
		if (text.length() > MAX_QUERY_LENGTH) text = text.substring(0, MAX_QUERY_LENGTH);
		return new SuggestResult(users.suggestUsers(viewer.userId(), text, MAX_USERS));
	}
}
