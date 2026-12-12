package vn.ishare.user.service.impl;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.discovery.dto.response.MentionSuggestionView;
import vn.ishare.user.dto.response.UserPresentation;
import vn.ishare.user.dto.response.ViewerContext;
import vn.ishare.user.service.interfaces.UserMentionQueryService;
import vn.ishare.user.service.interfaces.UserPresentationService;
import vn.ishare.user.service.interfaces.UserPresentationService.Surface;
import vn.ishare.user.service.interfaces.ViewerAccessService;

@Service
public class UserMentionQueryServiceImpl implements UserMentionQueryService {

	private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");

	private final JdbcTemplate sql;
	private final UserPresentationService userPresentationService;
	private final ViewerAccessService viewerAccessService;

	public UserMentionQueryServiceImpl(
		JdbcTemplate sql,
		UserPresentationService userPresentationService,
		ViewerAccessService viewerAccessService) {
		this.sql = sql;
		this.userPresentationService = userPresentationService;
		this.viewerAccessService = viewerAccessService;
	}

	@Override
	@Transactional(readOnly = true)
	public List<MentionSuggestionView> suggest(
		CurrentUser actor,
		@Nullable String query,
		@Nullable Long groupId,
		int limit) {
		long actorUserId = actor.userId();
		int cap = Math.max(1, Math.min(limit, 5));
		String normQ = normalize(query);

		Set<Long> followedIds = new HashSet<>(sql.queryForList(
			"select followed_user_id from follows where follower_id = ? and followed_user_id is not null",
			Long.class, actorUserId));
		Set<Long> groupMemberIds = groupId == null
			? Set.of()
			: new HashSet<>(sql.queryForList(
				"select user_id from group_members where group_id = ?",
				Long.class, groupId));

		List<CandidateRow> rows = sql.query(
			"""
			select id, username, display_name
			from users
			where status = 'ACTIVE'
				and verification_level = 'SETUP_COMPLETED'
				and id <> ?
				and username is not null
			order by id asc
			""",
			(rs, rowNum) -> new CandidateRow(
				rs.getLong("id"),
				rs.getString("username"),
				rs.getString("display_name")),
			actorUserId);

		record Ranked(CandidateRow row, int tier, int matchRank) {}

		List<Ranked> matches = new ArrayList<>();
		for (CandidateRow row : rows) {
			int matchRank = scoreMatch(normQ, row.username(), row.displayName());
			if (matchRank < 0) {
				continue;
			}
			int tier = followedIds.contains(row.id())
				? 0
				: (groupMemberIds.contains(row.id()) ? 1 : 2);
			matches.add(new Ranked(row, tier, matchRank));
		}

		matches.sort(Comparator
			.comparingInt(Ranked::tier)
			.thenComparingInt(Ranked::matchRank)
			.thenComparing(r -> r.row().displayName() != null ? r.row().displayName() : r.row().username(),
				String.CASE_INSENSITIVE_ORDER));

		List<CandidateRow> top = matches.stream().limit(cap).map(Ranked::row).toList();
		if (top.isEmpty()) {
			return List.of();
		}

		Set<Long> topIds = top.stream().map(CandidateRow::id).collect(Collectors.toSet());
		ViewerContext viewerCtx = viewerAccessService.resolveViewer(Optional.of(actor));
		Map<Long, UserPresentation> presented = userPresentationService.present(
			topIds,
			viewerCtx,
			Surface.COMMENT);

		return top.stream()
			.map(row -> {
				UserPresentation p = presented.get(row.id());
				String displayName = p != null && p.displayName() != null
					? p.displayName()
					: (row.displayName() != null ? row.displayName() : row.username());
				String avatarUrl = p != null ? p.avatarUrl() : null;
				return new MentionSuggestionView(row.id(), row.username(), displayName, avatarUrl);
			})
			.toList();
	}

	private static int scoreMatch(String normQ, @Nullable String username, @Nullable String displayName) {
		if (normQ.isEmpty()) {
			return 0;
		}
		String u = normalize(username);
		String d = normalize(displayName);
		if (u.startsWith(normQ) || d.startsWith(normQ)) {
			return 0;
		}
		if (u.contains(normQ) || d.contains(normQ)) {
			return 1;
		}
		if (normQ.length() >= 3 && (isFuzzyPrefixOrWord(normQ, u) || isFuzzyPrefixOrWord(normQ, d))) {
			return 2;
		}
		return -1;
	}

	private static boolean isFuzzyPrefixOrWord(String query, String target) {
		if (target.isEmpty()) {
			return false;
		}
		for (String part : target.split("[\\s_]+")) {
			if (part.isEmpty()) continue;
			String slice = part.length() > query.length() ? part.substring(0, query.length()) : part;
			if (editDistanceAtMostOne(query, slice)) {
				return true;
			}
		}
		return false;
	}

	private static boolean editDistanceAtMostOne(String a, String b) {
		if (Math.abs(a.length() - b.length()) > 1) return false;
		int i = 0, j = 0, diffs = 0;
		while (i < a.length() && j < b.length()) {
			if (a.charAt(i) == b.charAt(j)) {
				i++;
				j++;
			} else {
				diffs++;
				if (diffs > 1) return false;
				if (a.length() > b.length()) i++;
				else if (b.length() > a.length()) j++;
				else { i++; j++; }
			}
		}
		if (i < a.length() || j < b.length()) diffs++;
		return diffs <= 1;
	}

	private static String normalize(@Nullable String raw) {
		if (raw == null) return "";
		String trimmed = raw.trim().toLowerCase(Locale.ROOT).replace('đ', 'd');
		String nfd = Normalizer.normalize(trimmed, Normalizer.Form.NFD);
		return DIACRITICS.matcher(nfd).replaceAll("");
	}

	private record CandidateRow(
		long id,
		String username,
		@Nullable String displayName) {}
}
