package vn.ishare.ai.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Applies PostgreSQL unique, partial, and XOR check constraints owned by the ai module. */
@Component
public class AiSchemaInitializer implements ApplicationRunner {

	private final JdbcTemplate jdbc;

	public AiSchemaInitializer(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void run(ApplicationArguments args) {
		jdbc.execute("""
			CREATE UNIQUE INDEX IF NOT EXISTS ux_ai_decision_logs_logical_call_id
			ON ai_decision_logs (logical_call_id)
			WHERE logical_call_id IS NOT NULL
			""");
		jdbc.execute("""
			CREATE INDEX IF NOT EXISTS ix_ai_decision_logs_post_created
			ON ai_decision_logs (post_id, created_at, id)
			WHERE post_id IS NOT NULL
			""");
		jdbc.execute("""
			CREATE INDEX IF NOT EXISTS ix_ai_decision_logs_comment_created
			ON ai_decision_logs (comment_id, created_at, id)
			WHERE comment_id IS NOT NULL
			""");
		ensureCheckConstraint(
			"ai_decision_logs",
			"ck_ai_decision_logs_subject_xor",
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
