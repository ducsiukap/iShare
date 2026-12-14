package vn.ishare.user.service.impl;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.dto.response.UserSuggestion;
import vn.ishare.user.service.interfaces.UserSearchService;

/** Needs the unaccent and pg_trgm extensions of the database (ARCH-001 §4.1). */
@Service
@Transactional(readOnly = true)
public class UserSearchServiceImpl implements UserSearchService {
	/** Below this trigram similarity a name is not a near match. */
	static final double NEAR_MATCH = 0.3;
	private static final String DISPLAY = "unaccent(lower(coalesce(u.display_name, '')))";
	private static final String USERNAME = "unaccent(lower(u.username))";

	private final JdbcTemplate sql;

	public UserSearchServiceImpl(JdbcTemplate sql) {
		this.sql = sql;
	}

	@Override
	public List<UserSuggestion> suggestUsers(@org.jspecify.annotations.Nullable Long viewerId, String query, int limit) {
		String text = query == null ? "" : query.strip();
		if (text.isEmpty()) return List.of();
		int cap = Math.max(1, Math.min(limit, 20));
		String escaped = escapeLike(text);
		String contains = "%" + escaped + "%";
		String prefix = escaped + "%";
		String match = "unaccent(lower(?))";
		return sql.query("""
			select u.id, u.username, u.display_name, p.avatar
			from users u left join profiles p on p.user_id = u.id
			where u.status = 'ACTIVE' and u.verification_level = 'SETUP_COMPLETED'
			  and u.username is not null and u.id <> coalesce(?, 0)
			  and (%1$s like %3$s escape '\\' or %2$s like %3$s escape '\\'
			       or similarity(%1$s, %4$s) > %5$s or similarity(%2$s, %4$s) > %5$s)
			order by case when %1$s like %6$s escape '\\' or %2$s like %6$s escape '\\' then 0
			              when %1$s like %3$s escape '\\' or %2$s like %3$s escape '\\' then 1 else 2 end,
			         greatest(similarity(%1$s, %4$s), similarity(%2$s, %4$s)) desc,
			         u.display_name, u.id
			limit ?
			""".formatted(DISPLAY, USERNAME, match, match, NEAR_MATCH, match),
			(rs, row) -> new UserSuggestion(rs.getLong("id"), rs.getString("username"),
				rs.getString("display_name") != null ? rs.getString("display_name") : rs.getString("username"),
				rs.getString("avatar")),
			viewerId, contains, contains, text, text, prefix, prefix, contains, contains, text, text, cap);
	}

	/** Makes %, _ and \ ordinary characters inside a LIKE pattern. */
	static String escapeLike(String text) {
		return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}
}
