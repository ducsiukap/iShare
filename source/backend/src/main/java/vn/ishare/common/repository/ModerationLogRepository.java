package vn.ishare.common.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ishare.common.entity.ModerationLog;

/**
 * Internal common persistence boundary for the staged moderation audit table.
 * Keep CRUD inside common; public audit contracts provide no edit/delete operation.
 * No command implementation may silently omit the deferred actor/target references.
 */
public interface ModerationLogRepository extends JpaRepository<ModerationLog, Long>, JpaSpecificationExecutor<ModerationLog> {}
