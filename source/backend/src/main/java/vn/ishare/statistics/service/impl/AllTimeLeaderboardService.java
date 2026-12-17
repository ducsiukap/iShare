package vn.ishare.statistics.service.impl;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.administration.service.sanction.SanctionPolicy;

@Service
public class AllTimeLeaderboardService {

	private final JdbcClient jdbc;
	private final Clock clock;

	public AllTimeLeaderboardService(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional
	public boolean recompute() {
		var now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
		// The unique period row serializes refreshes and preserves the snapshot across restarts.
		var boardId = jdbc.sql("""
			insert into leaderboards (period, computed_at)
			values ('ALL_TIME', :now)
			on conflict (period) do update set computed_at = excluded.computed_at
			where leaderboards.computed_at < :hourStart
			returning id
			""")
			.param("now", now)
			.param("hourStart", now.truncatedTo(ChronoUnit.HOURS))
			.query(Long.class)
			.optional();
		if (boardId.isEmpty()) {
			return false;
		}

		jdbc.sql("delete from leaderboard_entries where leaderboard_id = :boardId")
			.param("boardId", boardId.get())
			.update();
		jdbc.sql("""
			insert into leaderboard_entries (leaderboard_id, user_id, grade_level, period_points, rank)
			select :boardId, u.id, p.grade_level, u.total_points,
			       cast(rank() over (order by u.total_points desc) as integer)
			from users u
			left join profiles p on p.user_id = u.id
			where u.status = 'ACTIVE' and u.total_points > 0
			  and not exists (
			      select 1 from user_warning_statuses w
			      where w.user_id = u.id and w.warning_count >= :heavyThreshold
			        and (w.probation_ends_at is null or w.probation_ends_at > :now)
			  )
			""")
			.param("boardId", boardId.get())
			.param("heavyThreshold", SanctionPolicy.HEAVY_THRESHOLD)
			.param("now", now)
			.update();
		return true;
	}
}
