package vn.ishare.post.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Applies PostgreSQL unique, partial-unique, and XOR check constraints owned by the post module. */
@Component
public class PostSchemaInitializer implements ApplicationRunner {

	private final JdbcTemplate jdbc;

	public PostSchemaInitializer(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void run(ApplicationArguments args) {
		jdbc.execute("""
			CREATE UNIQUE INDEX IF NOT EXISTS uq_poll_selections_option_voter
			ON poll_selections (poll_option_id, voter_id)
			""");
		jdbc.execute("""
			CREATE UNIQUE INDEX IF NOT EXISTS uq_upvotes_actor_post
			ON upvotes (upvoter_id, post_id)
			WHERE upvoter_id IS NOT NULL AND post_id IS NOT NULL
			""");
		jdbc.execute("""
			CREATE UNIQUE INDEX IF NOT EXISTS uq_upvotes_actor_comment
			ON upvotes (upvoter_id, comment_id)
			WHERE upvoter_id IS NOT NULL AND comment_id IS NOT NULL
			""");
		jdbc.execute("""
			CREATE UNIQUE INDEX IF NOT EXISTS uq_mentions_user_post
			ON mentions (mentioned_user_id, post_id)
			WHERE post_id IS NOT NULL
			""");
		jdbc.execute("""
			CREATE UNIQUE INDEX IF NOT EXISTS uq_mentions_user_comment
			ON mentions (mentioned_user_id, comment_id)
			WHERE comment_id IS NOT NULL
			""");
		ensureCheckConstraint(
			"upvotes",
			"chk_upvotes_single_target",
			"(post_id IS NULL) <> (comment_id IS NULL)"
		);
		ensureCheckConstraint(
			"mentions",
			"chk_mentions_single_target",
			"(post_id IS NULL) <> (comment_id IS NULL)"
		);
	}

	private void ensureCheckConstraint(String table, String constraint, String expression) {
		Integer exists = jdbc.queryForObject("""
			SELECT COUNT(*) FROM pg_constraint c
			JOIN pg_class t ON c.conrelid = t.oid
			JOIN pg_namespace n ON t.relnamespace = n.oid
			WHERE n.nspname = current_schema()
			  AND t.relname = ?
			  AND c.conname = ?
			""", Integer.class, table, constraint);
		if (exists == null || exists == 0) {
			jdbc.execute("ALTER TABLE " + table + " ADD CONSTRAINT " + constraint + " CHECK (" + expression + ")");
		}
	}
}
