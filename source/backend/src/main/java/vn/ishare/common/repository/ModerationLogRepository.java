package vn.ishare.common.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ishare.common.entity.ModerationLog;

/**
 * Internal common persistence boundary for the moderation audit table.
 * Keep CRUD inside common; public audit contracts provide no edit/delete operation.
 * Reference IDs must not be silently omitted by command implementations.
 */
public interface ModerationLogRepository extends JpaRepository<ModerationLog, Long>, JpaSpecificationExecutor<ModerationLog> {}
